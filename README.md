<div align="center">

# ATLAS

**Adaptive Task & Load Allocation System**

<img alt="Java 21" src="https://img.shields.io/badge/Java-21-b65316"> <img alt="Build with Maven" src="https://img.shields.io/badge/build-Maven-416681"> <img alt="Storage SQLite" src="https://img.shields.io/badge/storage-SQLite-176783"> <a href="LICENSE"><img alt="License GPL v3" src="https://img.shields.io/badge/license-GPLv3-286b50"></a>

</div>

ATLAS is a terminal-based workload scheduling simulator. Give virtual compute nodes CPU and memory budgets, submit jobs with deadlines and dependencies, and see which jobs run, which nodes handle them, and which jobs miss their deadlines.

## Quick start

Install JDK 21 and Apache Maven, then run:

```sh
git clone https://github.com/muhammadwali0/atlas.git
cd atlas
mvn clean package
java -jar target/atlas-terminal-jar-with-dependencies.jar
```

A new database starts with two compute nodes. To try a dispatch, press **W** and enter `probe`, `2`, `1`, `3`, `5`, `4`, and `cache-a` at the successive prompts. Press Enter for an empty dependency, then **R** to dispatch. In a fresh simulation the job finishes at tick 5, one tick past its deadline. Press **A** to inspect the telemetry.

## Operating the dashboard

| Key | Action |
| --- | --- |
| N | Register a node with CPU and memory capacity |
| W | Submit a workload, optionally depending on an existing workload |
| R | Dispatch eligible workloads and leave blocked jobs pending |
| A | Jump to telemetry |
| J / K | Page forward or backward |
| Q | Quit and restore the terminal |

An interactive terminal with `stty` enables full-screen mode. Forms accept one field per line. Piped sessions use line commands. Set `NO_COLOR=1` for monochrome output. ATLAS creates `data/atlas.db` relative to the launch directory. Launch from the same directory to resume that simulation.

## Scheduling and data structures

The scheduler visits higher priorities first and picks the eligible node with the most available CPU. CPU and memory must both fit. A dependency must complete before its dependent workload can run. Each execution advances the simulated clock by its duration.

Custom linked lists track pending and completed work. Resizable arrays store telemetry, and an LRU cache tracks resource reuse. Insertion sort ranks workloads by priority. Backend helpers also implement bubble sort by deadline, selection sort by memory, linear and binary lookup, and recursive dependency-memory totals.

## Development

Run `mvn test` for the JUnit suite. For a quick in-memory example after building, run `java -cp target/classes edu.atlas.AtlasConsoleDemo`. See the [contributing guide](CONTRIBUTING.md) for project layout and pull request conventions.

## License

ATLAS is licensed under the GNU General Public License, version 3 only (`GPL-3.0-only`). See [LICENSE](LICENSE).
