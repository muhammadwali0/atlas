package edu.atlas;

import java.util.List;

public final class AdaptiveScheduler {
    public List<Workload> rank(SinglyLinkedList<Workload> pending) {
        return WorkloadSorter.insertionByPriority(pending);
    }

    public ComputeNode selectNode(List<ComputeNode> nodes, Workload workload) {
        ComputeNode selected = null;
        for (ComputeNode node : nodes) {
            if (node.canRun(workload) && (selected == null || node.availableCpu() > selected.availableCpu())) {
                selected = node;
            }
        }
        return selected;
    }
}
