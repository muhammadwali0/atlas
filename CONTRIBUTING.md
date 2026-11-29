# Contributing to ATLAS

Use JDK 21 and Maven. Run `mvn clean verify` from the repository root before opening a pull request.

## Where to make a change

Production code lives under `src/main/java/edu/atlas/`. Start with `AtlasApplication` for terminal interaction, `AdaptiveScheduler` for ranking and node selection, `AtlasSystem` for dispatch and telemetry, or `AtlasRepository` for SQLite persistence. Use four-space indentation, UpperCamelCase for types, and lowerCamelCase for methods and variables.

Place JUnit Jupiter tests under `src/test/java/edu/atlas/`. For scheduling changes, assert execution order and which workloads remain pending. For persistence changes, use a temporary database and reopen it to verify restoration. Keep generated JARs and local simulation data out of commits.

## Submitting changes

Group related changes into a focused commit with an imperative Conventional Commit subject, such as `fix(scheduler): retain jobs that exceed node capacity`. Explain the user-visible effect in the pull request and include the verification command and result. Link a related issue if one exists. For dashboard changes, include a terminal capture or a short before-and-after example.
