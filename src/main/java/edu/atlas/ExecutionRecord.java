package edu.atlas;

public record ExecutionRecord(String workloadId, String nodeId, int finishTime, boolean deadlineMissed) { }
