package edu.atlas;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class AtlasRepository implements AutoCloseable {
    private final Connection connection;

    public AtlasRepository(Path databasePath) {
        try {
            Path parent = databasePath.toAbsolutePath().getParent();
            if (parent != null) Files.createDirectories(parent);
            connection = DriverManager.getConnection("jdbc:sqlite:" + databasePath.toAbsolutePath());
            createSchema();
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot open ATLAS database", exception);
        }
    }

    public void saveNode(ComputeNode node) {
        execute("INSERT INTO nodes (id, cpu_capacity, memory_capacity) VALUES (?, ?, ?) "
                        + "ON CONFLICT(id) DO UPDATE SET cpu_capacity = excluded.cpu_capacity, memory_capacity = excluded.memory_capacity",
                node.id(), node.cpuCapacity(), node.memoryCapacity());
    }

    public void saveWorkload(Workload workload, WorkloadStatus status) {
        execute("INSERT INTO workloads (id, priority, cpu_required, memory_required, duration, deadline, resource_key, dependency_id, status) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT(id) DO UPDATE SET status = excluded.status",
                workload.id(), workload.priority(), workload.cpuRequired(), workload.memoryRequired(), workload.duration(),
                workload.deadline(), workload.resourceKey(), workload.dependency() == null ? null : workload.dependency().id(), status.name());
    }

    public void saveExecution(ExecutionRecord record) {
        execute("INSERT INTO execution_history (workload_id, node_id, finish_time, deadline_missed) VALUES (?, ?, ?, ?)",
                record.workloadId(), record.nodeId(), record.finishTime(), record.deadlineMissed() ? 1 : 0);
    }

    public List<ExecutionRecord> loadHistory() {
        List<ExecutionRecord> history = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT * FROM execution_history ORDER BY id")) {
            while (rows.next()) history.add(new ExecutionRecord(rows.getString("workload_id"), rows.getString("node_id"),
                    rows.getInt("finish_time"), rows.getInt("deadline_missed") != 0));
            return history;
        } catch (SQLException exception) { throw failure(exception); }
    }

    public List<ComputeNode> loadNodes() {
        List<ComputeNode> nodes = new ArrayList<>();
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery("SELECT * FROM nodes ORDER BY id")) {
            while (rows.next()) nodes.add(new ComputeNode(rows.getString("id"), rows.getInt("cpu_capacity"), rows.getInt("memory_capacity")));
            return nodes;
        } catch (SQLException exception) { throw failure(exception); }
    }

    public List<StoredWorkload> loadWorkloads() {
        Map<String, RawWorkload> raw = new java.util.LinkedHashMap<>();
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery("SELECT * FROM workloads ORDER BY rowid")) {
            while (rows.next()) raw.put(rows.getString("id"), new RawWorkload(rows));
        } catch (SQLException exception) { throw failure(exception); }
        Map<String, Workload> built = new HashMap<>();
        List<StoredWorkload> results = new ArrayList<>();
        for (RawWorkload workload : raw.values()) results.add(new StoredWorkload(build(workload.id, raw, built), workload.status));
        return results;
    }

    @Override public void close() {
        try { connection.close(); } catch (SQLException exception) { throw failure(exception); }
    }

    private Workload build(String id, Map<String, RawWorkload> raw, Map<String, Workload> built) {
        if (built.containsKey(id)) return built.get(id);
        RawWorkload value = raw.get(id);
        Workload dependency = value.dependencyId == null ? null : build(value.dependencyId, raw, built);
        Workload workload = new Workload(value.id, value.priority, value.cpu, value.memory, value.duration, value.deadline, value.resource, dependency);
        built.put(id, workload);
        return workload;
    }

    private void createSchema() {
        execute("CREATE TABLE IF NOT EXISTS nodes (id TEXT PRIMARY KEY, cpu_capacity INTEGER NOT NULL, memory_capacity INTEGER NOT NULL)");
        execute("CREATE TABLE IF NOT EXISTS workloads (id TEXT PRIMARY KEY, priority INTEGER NOT NULL, cpu_required INTEGER NOT NULL, memory_required INTEGER NOT NULL, duration INTEGER NOT NULL, deadline INTEGER NOT NULL, resource_key TEXT NOT NULL, dependency_id TEXT, status TEXT NOT NULL)");
        execute("CREATE TABLE IF NOT EXISTS execution_history (id INTEGER PRIMARY KEY, workload_id TEXT NOT NULL, node_id TEXT NOT NULL, finish_time INTEGER NOT NULL, deadline_missed INTEGER NOT NULL)");
    }

    private void execute(String sql, Object... values) {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < values.length; index++) statement.setObject(index + 1, values[index]);
            statement.executeUpdate();
        } catch (SQLException exception) { throw failure(exception); }
    }

    private IllegalStateException failure(SQLException exception) { return new IllegalStateException("ATLAS database operation failed", exception); }

    public record StoredWorkload(Workload workload, WorkloadStatus status) { }

    private static final class RawWorkload {
        private final String id;
        private final int priority, cpu, memory, duration, deadline;
        private final String resource, dependencyId;
        private final WorkloadStatus status;
        private RawWorkload(ResultSet rows) throws SQLException {
            id = rows.getString("id"); priority = rows.getInt("priority"); cpu = rows.getInt("cpu_required");
            memory = rows.getInt("memory_required"); duration = rows.getInt("duration"); deadline = rows.getInt("deadline");
            resource = rows.getString("resource_key"); dependencyId = rows.getString("dependency_id");
            status = WorkloadStatus.valueOf(rows.getString("status"));
        }
    }
}
