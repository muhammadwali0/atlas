package edu.atlas;

public record Workload(String id, int priority, int cpuRequired, int memoryRequired,
                       int duration, int deadline, String resourceKey, Workload dependency) {
    public Workload {
        if (id == null || id.isBlank() || priority < 1 || cpuRequired < 1 || memoryRequired < 1
                || duration < 1 || deadline < 1 || resourceKey == null || resourceKey.isBlank()) {
            throw new IllegalArgumentException("Workload values must be positive and complete");
        }
    }

    public int totalDependencyMemory() {
        return memoryRequired + (dependency == null ? 0 : dependency.totalDependencyMemory());
    }
}
