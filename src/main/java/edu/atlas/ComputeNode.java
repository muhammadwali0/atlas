package edu.atlas;

public final class ComputeNode {
    private final String id;
    private final int cpuCapacity;
    private final int memoryCapacity;
    private int usedCpu;
    private int usedMemory;
    private int peakCpu;
    private int peakMemory;

    public ComputeNode(String id, int cpuCapacity, int memoryCapacity) {
        if (id == null || id.isBlank() || cpuCapacity < 1 || memoryCapacity < 1) {
            throw new IllegalArgumentException("Node id and capacities must be positive");
        }
        this.id = id;
        this.cpuCapacity = cpuCapacity;
        this.memoryCapacity = memoryCapacity;
    }

    public boolean canRun(Workload workload) {
        return usedCpu + workload.cpuRequired() <= cpuCapacity
                && usedMemory + workload.memoryRequired() <= memoryCapacity;
    }

    public void allocate(Workload workload) {
        if (!canRun(workload)) {
            throw new IllegalStateException("Insufficient capacity on " + id);
        }
        usedCpu += workload.cpuRequired();
        usedMemory += workload.memoryRequired();
        peakCpu = Math.max(peakCpu, usedCpu);
        peakMemory = Math.max(peakMemory, usedMemory);
    }

    public void release(Workload workload) {
        usedCpu -= workload.cpuRequired();
        usedMemory -= workload.memoryRequired();
    }

    public String id() { return id; }
    public int cpuCapacity() { return cpuCapacity; }
    public int memoryCapacity() { return memoryCapacity; }
    public int availableCpu() { return cpuCapacity - usedCpu; }
    public int availableMemory() { return memoryCapacity - usedMemory; }
    public int cpuUtilization() { return usedCpu * 100 / cpuCapacity; }
    public int memoryUtilization() { return usedMemory * 100 / memoryCapacity; }
    public int peakCpuUtilization() { return peakCpu * 100 / cpuCapacity; }
    public int peakMemoryUtilization() { return peakMemory * 100 / memoryCapacity; }
}
