package edu.atlas;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;
import java.util.ArrayList;
import java.nio.charset.StandardCharsets;

public final class AtlasApplication {
    private final AtlasSystem atlas;
    private final BufferedReader input;
    private final PrintStream out;
    private final boolean terminal;
    private final boolean color;

    AtlasApplication(AtlasSystem atlas, BufferedReader input, PrintStream out, boolean terminal) {
        this.atlas = atlas;
        this.input = input;
        this.out = out;
        this.terminal = terminal;
        color = terminal && System.getenv("NO_COLOR") == null;
    }

    public static void main(String[] args) throws IOException {
        try (AtlasRepository repository = new AtlasRepository(Path.of("data", "atlas.db"))) {
            AtlasSystem atlas = new AtlasSystem(4, repository);
            atlas.restore(repository.loadNodes(), repository.loadWorkloads());
            if (atlas.nodes().isEmpty()) {
                atlas.addNode(new ComputeNode("node-a", 8, 16));
                atlas.addNode(new ComputeNode("node-b", 4, 8));
            }
            new AtlasApplication(atlas, new BufferedReader(new InputStreamReader(System.in)), System.out,
                    System.console() != null && !"dumb".equals(System.getenv("TERM"))).run();
        }
    }

    void run() throws IOException {
        String original = terminal ? stty("-g") : "";
        boolean full = !original.isEmpty();
        Thread cleanup = new Thread(() -> {
            stty(original);
            out.print("\033[0m\033[?25h\033[?1049l");
            out.flush();
        });
        if (full) Runtime.getRuntime().addShutdownHook(cleanup);
        try {
            if (full) { raw(); out.print("\033[?1049h"); }
            String message = "";
            String lastSize = "";
            int offset = 0;
            int page = 1;
            List<String> rows = List.of();
            int width = 80;
            while (true) {
                String size = full ? stty("size") : "";
                if (!full || !size.equals(lastSize) || lastSize.isEmpty()) {
                    int height = 24;
                    width = 80;
                    if (size.matches("[1-9][0-9]* [1-9][0-9]*")) {
                        String[] dimensions = size.split(" ");
                        height = Integer.parseInt(dimensions[0]);
                        width = Integer.parseInt(dimensions[1]);
                    }
                    rows = dashboard(full && width >= 104, width);
                    page = Math.max(1, height - 5);
                    offset = Math.clamp(offset, 0, Math.max(0, rows.size() - page));
                    render(rows, offset, page, width, full, message);
                    lastSize = size;
                }
                String command;
                if (full) {
                    if (!input.ready()) {
                        try { Thread.sleep(180); }
                        catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); return; }
                        continue;
                    }
                    int key = input.read();
                    if (key < 0 || key == 4) return;
                    command = String.valueOf((char) key);
                } else command = read("atlas");
                lastSize = "";
                try {
                    switch (command.toLowerCase(java.util.Locale.ROOT)) {
                        case "q" -> { return; }
                        case "j" -> offset += page;
                        case "k" -> offset -= page;
                        case "n", "w" -> {
                            if (full) {
                                stty(original);
                                out.print("\033[2J\033[H\033[?25h");
                                out.println(ink("1;36", command.equalsIgnoreCase("n") ? "REGISTER NODE" : "SUBMIT WORKLOAD"));
                            }
                            try { message = command.equalsIgnoreCase("n") ? addNode() : submit(); }
                            finally { if (full) raw(); }
                        }
                        case "r" -> {
                            int before = atlas.completedCount();
                            atlas.runAll();
                            message = "Dispatch complete. Executed " + (atlas.completedCount() - before)
                                    + ", pending " + atlas.pendingCount() + ".";
                        }
                        case "a" -> offset = Math.max(0, rows.indexOf("◆ TELEMETRY"));
                        default -> message = "Choose a key from the command bar.";
                    }
                } catch (IllegalArgumentException exception) {
                    message = "Rejected / " + exception.getMessage();
                }
            }
        } catch (EOFException end) {
            // EOF also cancels a partially entered form.
        } finally {
            if (full) {
                cleanup.run();
                Runtime.getRuntime().removeShutdownHook(cleanup);
            }
        }
    }

    private List<String> dashboard(boolean wide, int width) {
        List<String> rows = new ArrayList<>();
        rows.add("◆ COMPUTE GRID");
        for (ComputeNode node : atlas.nodes()) {
            rows.add("  " + safe(node.id()) + "   /   " + node.cpuCapacity() + " CPU   " + node.memoryCapacity() + " MEM");
            rows.add("    peak CPU " + meter(node.peakCpuUtilization()) + "   MEM " + meter(node.peakMemoryUtilization()));
        }
        rows.add("");
        List<String> metrics = PerformanceAnalytics.summary(atlas).lines().map(line -> "  " + safe(line)).toList();
        if (wide) {
            int split = width * 3 / 5;
            while (rows.size() <= metrics.size()) rows.add("");
            for (int i = 0; i < rows.size(); i++) {
                String left = clip(rows.get(i), split - 2);
                String right = i == 0 ? "◆ TELEMETRY" : i <= metrics.size() ? metrics.get(i - 1) : "";
                rows.set(i, left + " ".repeat(split - left.length()) + "│  " + right);
            }
            rows.add("");
        }
        rows.add("◆ WORKLOAD REGISTRY");
        rows.add("  STATE       PRIORITY   DEADLINE   WORKLOAD");
        for (Workload workload : atlas.workloads()) {
            rows.add("  %-10s  %-9d  %-9d  %s".formatted(atlas.statusOf(workload.id()),
                    workload.priority(), workload.deadline(), safe(workload.id())));
        }
        if (atlas.workloads().isEmpty()) rows.add("  Queue empty. Press W to submit a workload.");
        rows.add("");
        if (!wide) {
            rows.add("◆ TELEMETRY");
            rows.addAll(metrics);
        }
        return rows;
    }

    private static String meter(int percent) {
        int filled = Math.clamp(percent / 10, 0, 10);
        return "█".repeat(filled) + "░".repeat(10 - filled) + " %3d%%".formatted(percent);
    }

    private void render(List<String> rows, int offset, int page, int width, boolean full, String message) {
        if (full) out.print("\033[?25l\033[H");
        line(" ATLAS  /  SCHEDULER CONTROL", width, "1;97;41", full);
        line(" T+" + atlas.elapsedTime() + " ticks    PENDING " + atlas.pendingCount()
                + "    COMPLETE " + atlas.completedCount(), width, "1;33", full);
        int count = full ? page : rows.size();
        for (int i = 0; i < count; i++) {
            int index = (full ? offset : 0) + i;
            String row = index < rows.size() ? rows.get(index) : "";
            if (row.startsWith("◆")) row += " " + "─".repeat(Math.max(0, width - row.length() - 1));
            line(row, width, row.startsWith("◆") ? "1;36" : "37", full);
        }
        line(message, width, "33", full);
        line(" N Node   W Workload   R Dispatch   A Telemetry", width, "1;30;46", full);
        String footer = " Q Quit   J Next   K Prev";
        if (full) footer += "    " + (offset + 1) + "–" + Math.min(rows.size(), offset + page) + "/" + rows.size();
        out.print(ink("36", clip(footer, width)));
        if (full) out.print("\033[K"); else out.println();
        out.flush();
    }

    private void line(String value, int width, String style, boolean full) {
        String visible = clip(value, width);
        if (full && style.contains(";4")) visible += " ".repeat(width - visible.length());
        if (full) out.print("\033[2K");
        out.print(ink(style, visible));
        if (full) out.print("\r\n"); else out.println();
    }

    private static String clip(String value, int width) {
        return value.substring(0, Math.min(value.length(), width));
    }

    private static String stty(String... options) {
        List<String> args = new ArrayList<>(List.of("stty"));
        args.addAll(List.of(options));
        try {
            Process process = new ProcessBuilder(args).redirectInput(ProcessBuilder.Redirect.INHERIT)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            String result = new String(process.getInputStream().readAllBytes(), StandardCharsets.US_ASCII).strip();
            return process.waitFor() == 0 ? result : "";
        } catch (IOException unavailable) { return ""; }
        catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); return ""; }
    }

    private static void raw() { stty("-icanon", "-echo", "min", "1", "time", "0"); }

    private String addNode() throws IOException {
        atlas.addNode(new ComputeNode(read("Node ID"), number("CPU capacity"), number("Memory capacity")));
        return "Node registered.";
    }

    private String submit() throws IOException {
        String id = read("Workload ID");
        int priority = number("Priority (higher first)");
        int cpu = number("CPU required");
        int memory = number("Memory required");
        int duration = number("Duration in ticks");
        int deadline = number("Deadline tick");
        String resource = read("Resource key");
        String dependency = read("Dependency ID (Enter for none)");
        Workload parent = atlas.findWorkloadLinear(dependency);
        if (!dependency.isEmpty() && parent == null) throw new IllegalArgumentException("Unknown dependency");
        atlas.submit(new Workload(id, priority, cpu, memory, duration, deadline, resource, parent));
        return "Workload queued.";
    }

    private String read(String label) throws IOException {
        out.print(ink("33", label + " > "));
        out.flush();
        String line = input.readLine();
        if (line == null) throw new EOFException();
        if (line.chars().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("Control character in input");
        return line.strip();
    }

    private int number(String label) throws IOException {
        String value = read(label);
        try { return Integer.parseInt(value); }
        catch (NumberFormatException exception) { throw new IllegalArgumentException(label + " requires a whole number"); }
    }

    private String ink(String code, String value) {
        return color ? "\033[" + code + "m" + value + "\033[0m" : value;
    }

    private static String safe(String value) {
        return value.replaceAll("[\\p{Cc}&&[^\n]]", "?");
    }
}
