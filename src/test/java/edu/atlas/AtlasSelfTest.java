package edu.atlas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public final class AtlasSelfTest {
    @Test
    void resumesTerminalDispatchAfterRestart(@TempDir Path directory) throws Exception {
        try (AtlasRepository repository = new AtlasRepository(directory.resolve("atlas.db"))) {
            AtlasSystem atlas = new AtlasSystem(4, repository);
            String commands = "n\ncore\n4\n8\nw\nprobe\n2\n1\n3\n5\n4\nk\n\nr\na\nq\n";
            var output = new java.io.ByteArrayOutputStream();
            new AtlasApplication(atlas, new java.io.BufferedReader(new java.io.StringReader(commands)),
                    new java.io.PrintStream(output), false).run();
            assertTrue(output.toString().contains("Dispatch complete. Executed 1"));
            assertFalse(output.toString().contains("Sort"));
            AtlasSystem restored = new AtlasSystem(4, repository);
            restored.restore(repository.loadNodes(), repository.loadWorkloads());
            assertEquals(atlas.history(), restored.history());
            assertEquals(5, restored.elapsedTime());
            assertEquals(PerformanceAnalytics.summary(atlas), PerformanceAnalytics.summary(restored));
        }
    }

    @Test
    void managesCacheAndSchedulesWorkloads() {
        LruCache cache = new LruCache(2);
        cache.access("a");
        cache.access("b");
        assertTrue(cache.access("a"));
        cache.access("c");
        assertFalse(cache.access("b"));

        AtlasSystem atlas = new AtlasSystem(2);
        atlas.addNode(new ComputeNode("node", 4, 8));
        Workload parent = new Workload("A", 1, 1, 2, 1, 10, "a", null);
        Workload child = new Workload("B", 5, 2, 4, 2, 5, "b", parent);
        atlas.submit(parent);
        atlas.submit(child);
        assertSame(parent, atlas.findWorkloadLinear("A"));
        assertSame(child, atlas.findWorkloadBinary("B"));
        assertEquals(6, child.totalDependencyMemory());
        atlas.runAll();
        assertEquals(2, atlas.completedCount());
        assertEquals("A", atlas.history().getFirst().workloadId());
        assertEquals("B", atlas.history().get(1).workloadId());
        assertEquals(3, atlas.telemetry().predictedMemoryRequirement());
        atlas.submit(new Workload("C", 1, 5, 1, 1, 20, "c", null));
        atlas.runAll();
        assertEquals(1, atlas.pendingCount());
    }

    @Test
    void sortsAndPersistsWorkloads(@TempDir Path temporaryDirectory) {
        Workload early = new Workload("early", 2, 1, 3, 1, 3, "a", null);
        Workload urgent = new Workload("urgent", 5, 1, 1, 1, 9, "b", early);
        Workload large = new Workload("large", 1, 1, 5, 1, 6, "c", null);
        List<Workload> workloads = List.of(early, urgent, large);
        assertEquals("urgent", WorkloadSorter.insertionByPriority(workloads).getFirst().id());
        assertEquals("early", WorkloadSorter.bubbleByDeadline(workloads).getFirst().id());
        assertEquals("urgent", WorkloadSorter.selectionByMemory(workloads).getFirst().id());

        try (AtlasRepository repository = new AtlasRepository(temporaryDirectory.resolve("atlas.db"))) {
            repository.saveNode(new ComputeNode("n1", 4, 8));
            repository.saveWorkload(early, WorkloadStatus.COMPLETED);
            repository.saveWorkload(urgent, WorkloadStatus.PENDING);
            assertEquals(1, repository.loadNodes().size());
            AtlasRepository.StoredWorkload restored = repository.loadWorkloads().stream()
                    .filter(row -> row.workload().id().equals("urgent")).findFirst().orElseThrow();
            assertEquals("urgent", restored.workload().id());
            assertEquals("early", restored.workload().dependency().id());
        }
    }
}
