package edu.atlas;

public final class AtlasConsoleDemo {
    private AtlasConsoleDemo() { }

    public static void main(String[] args) {
        AtlasSystem atlas = new AtlasSystem(2);
        atlas.addNode(new ComputeNode("node-a", 8, 16));
        Workload parent = new Workload("WL-100", 3, 2, 4, 3, 8, "vision-model", null);
        atlas.submit(parent);
        atlas.submit(new Workload("WL-101", 5, 4, 6, 2, 5, "risk-model", parent));
        atlas.runAll();
        System.out.println("ATLAS\n" + PerformanceAnalytics.summary(atlas));
    }
}
