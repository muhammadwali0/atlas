package edu.atlas;

public final class Telemetry {
    private int[] durations = new int[8];
    private int[] memory = new int[8];
    private int size;

    public void record(Workload workload) {
        ensureCapacity();
        durations[size] = workload.duration();
        memory[size++] = workload.memoryRequired();
    }

    public int averageDuration() { return average(durations); }
    public int predictedMemoryRequirement() { return average(memory); }
    public int size() { return size; }

    private int average(int[] values) {
        if (size == 0) return 0;
        int total = 0;
        for (int index = 0; index < size; index++) total += values[index];
        return total / size;
    }

    private void ensureCapacity() {
        if (size < durations.length) return;
        int[] expandedDurations = new int[durations.length * 2];
        int[] expandedMemory = new int[memory.length * 2];
        System.arraycopy(durations, 0, expandedDurations, 0, size);
        System.arraycopy(memory, 0, expandedMemory, 0, size);
        durations = expandedDurations;
        memory = expandedMemory;
    }
}
