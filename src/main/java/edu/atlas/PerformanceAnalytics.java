package edu.atlas;

public final class PerformanceAnalytics {
    private PerformanceAnalytics() { }

    public static String summary(AtlasSystem atlas) {
        int completed = atlas.completedCount();
        int averageLatency = completed == 0 ? 0 : atlas.elapsedTime() / completed;
        String bottleneck = atlas.nodes().stream().max(java.util.Comparator.comparingInt(ComputeNode::peakMemoryUtilization))
                .map(ComputeNode::id).orElse("none");
        return "Completed: " + completed + "\nPending: " + atlas.pendingCount() + "\nAverage latency: " + averageLatency
                + " ticks\nAverage duration: " + atlas.telemetry().averageDuration() + " ticks\nPredicted memory requirement: "
                + atlas.telemetry().predictedMemoryRequirement() + " units\nMemory bottleneck: " + bottleneck
                + "\nDeadline misses: " + atlas.deadlineMisses() + "\nCache hit rate: " + atlas.cache().hitRate() + "%";
    }
}
