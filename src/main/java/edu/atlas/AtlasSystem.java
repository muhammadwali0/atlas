package edu.atlas;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class AtlasSystem {
    private final List<ComputeNode> nodes = new ArrayList<>();
    private final SinglyLinkedList<Workload> pending = new SinglyLinkedList<>();
    private final SinglyLinkedList<Workload> completed = new SinglyLinkedList<>();
    private final List<Workload> registry = new ArrayList<>();
    private final LruCache cache;
    private final AdaptiveScheduler scheduler = new AdaptiveScheduler();
    private final AtlasRepository repository;
    private final List<ExecutionRecord> history = new ArrayList<>();
    private final java.util.Map<String, WorkloadStatus> statuses = new java.util.HashMap<>();
    private final Telemetry telemetry = new Telemetry();
    private int elapsedTime;
    private int deadlineMisses;

    public AtlasSystem(int cacheCapacity) { this(cacheCapacity, null); }

    public AtlasSystem(int cacheCapacity, AtlasRepository repository) {
        cache = new LruCache(cacheCapacity);
        this.repository = repository;
    }

    public void addNode(ComputeNode node) {
        if (nodes.stream().anyMatch(existing -> existing.id().equals(node.id()))) throw new IllegalArgumentException("Duplicate node: " + node.id());
        if (repository != null) repository.saveNode(node);
        nodes.add(node);
    }

    public void submit(Workload workload) {
        if (findWorkloadLinear(workload.id()) != null) throw new IllegalArgumentException("Duplicate workload: " + workload.id());
        if (repository != null) repository.saveWorkload(workload, WorkloadStatus.PENDING);
        registry.add(workload);
        pending.add(workload);
        statuses.put(workload.id(), WorkloadStatus.PENDING);
    }

    public void runAll() {
        List<Workload> remaining = scheduler.rank(pending);
        while (!pending.isEmpty()) pending.removeFirst();
        boolean progressed;
        do {
            progressed = false;
            for (int index = 0; index < remaining.size();) {
                Workload workload = remaining.get(index);
                if (workload.dependency() != null && statusOf(workload.dependency().id()) != WorkloadStatus.COMPLETED) {
                    index++;
                    continue;
                }
                ComputeNode node = scheduler.selectNode(nodes, workload);
                if (node == null) {
                    index++;
                    continue;
                }
                execute(workload, node);
                remaining.remove(index);
                progressed = true;
            }
        } while (progressed && !remaining.isEmpty());
        for (Workload workload : remaining) pending.add(workload);
    }

    public Workload findWorkloadLinear(String id) {
        for (Workload workload : registry) if (workload.id().equals(id)) return workload;
        return null;
    }

    public Workload findWorkloadBinary(String id) {
        List<Workload> sorted = new ArrayList<>(registry);
        sorted.sort(Comparator.comparing(Workload::id));
        int low = 0;
        int high = sorted.size() - 1;
        while (low <= high) {
            int middle = (low + high) >>> 1;
            int comparison = sorted.get(middle).id().compareTo(id);
            if (comparison == 0) return sorted.get(middle);
            if (comparison < 0) low = middle + 1; else high = middle - 1;
        }
        return null;
    }

    public List<ComputeNode> nodes() { return List.copyOf(nodes); }
    public List<Workload> workloads() { return List.copyOf(registry); }
    public List<ExecutionRecord> history() { return List.copyOf(history); }
    public WorkloadStatus statusOf(String workloadId) { return statuses.get(workloadId); }
    public int completedCount() { return completed.size(); }
    public int pendingCount() { return pending.size(); }
    public int elapsedTime() { return elapsedTime; }
    public int deadlineMisses() { return deadlineMisses; }
    public LruCache cache() { return cache; }
    public Telemetry telemetry() { return telemetry; }

    public void restore(List<ComputeNode> storedNodes, List<AtlasRepository.StoredWorkload> storedWorkloads) {
        for (ComputeNode node : storedNodes) nodes.add(node);
        for (AtlasRepository.StoredWorkload stored : storedWorkloads) {
            Workload workload = stored.workload();
            registry.add(workload);
            statuses.put(workload.id(), stored.status());
            if (stored.status() == WorkloadStatus.PENDING) pending.add(workload); else completed.add(workload);
        }
        if (repository != null) {
            for (ExecutionRecord record : repository.loadHistory()) {
                Workload workload = findWorkloadLinear(record.workloadId());
                history.add(record);
                elapsedTime += workload.duration();
                if (record.deadlineMissed()) deadlineMisses++;
                telemetry.record(workload);
                cache.access(workload.resourceKey());
                for (ComputeNode node : nodes) {
                    if (node.id().equals(record.nodeId())) {
                        node.allocate(workload);
                        node.release(workload);
                        break;
                    }
                }
            }
        }
    }

    private void execute(Workload workload, ComputeNode node) {
        node.allocate(workload);
        cache.access(workload.resourceKey());
        elapsedTime += workload.duration();
        boolean deadlineMissed = elapsedTime > workload.deadline();
        if (deadlineMissed) deadlineMisses++;
        node.release(workload);
        completed.add(workload);
        telemetry.record(workload);
        statuses.put(workload.id(), WorkloadStatus.COMPLETED);
        ExecutionRecord record = new ExecutionRecord(workload.id(), node.id(), elapsedTime, deadlineMissed);
        history.add(record);
        if (repository != null) {
            repository.saveWorkload(workload, WorkloadStatus.COMPLETED);
            repository.saveExecution(record);
        }
    }
}
