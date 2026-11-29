package edu.atlas;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class WorkloadSorter {
    private static final Comparator<Workload> PRIORITY_ORDER = Comparator
            .comparingInt(Workload::priority).reversed()
            .thenComparingInt(Workload::deadline)
            .thenComparingInt(Workload::cpuRequired);

    private WorkloadSorter() { }

    public static List<Workload> insertionByPriority(Iterable<Workload> workloads) {
        List<Workload> sorted = copy(workloads);
        for (int index = 1; index < sorted.size(); index++) {
            Workload candidate = sorted.get(index);
            int previous = index - 1;
            while (previous >= 0 && PRIORITY_ORDER.compare(candidate, sorted.get(previous)) < 0) {
                sorted.set(previous + 1, sorted.get(previous--));
            }
            sorted.set(previous + 1, candidate);
        }
        return sorted;
    }

    public static List<Workload> bubbleByDeadline(Iterable<Workload> workloads) {
        List<Workload> sorted = copy(workloads);
        for (int upper = sorted.size() - 1; upper > 0; upper--) {
            for (int index = 0; index < upper; index++) {
                if (sorted.get(index).deadline() > sorted.get(index + 1).deadline()) swap(sorted, index, index + 1);
            }
        }
        return sorted;
    }

    public static List<Workload> selectionByMemory(Iterable<Workload> workloads) {
        List<Workload> sorted = copy(workloads);
        for (int index = 0; index < sorted.size() - 1; index++) {
            int minimum = index;
            for (int candidate = index + 1; candidate < sorted.size(); candidate++) {
                if (sorted.get(candidate).memoryRequired() < sorted.get(minimum).memoryRequired()) minimum = candidate;
            }
            swap(sorted, index, minimum);
        }
        return sorted;
    }

    private static List<Workload> copy(Iterable<Workload> workloads) {
        List<Workload> copy = new ArrayList<>();
        for (Workload workload : workloads) copy.add(workload);
        return copy;
    }

    private static void swap(List<Workload> workloads, int first, int second) {
        Workload value = workloads.get(first);
        workloads.set(first, workloads.get(second));
        workloads.set(second, value);
    }
}
