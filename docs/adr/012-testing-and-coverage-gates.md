# ADR-012: 95% coverage gates, including models

**Status:** accepted, 2026-12-24

**Decision.** The build fails below 95% for backend lines and branches, frontend statements, branches, functions and lines, every BPMN process, and the rules of every decision table.

- **Processes:** `ProcessTestEngine` wraps `operaton-process-test-coverage`. Coverage is measured per test class, so there is one test class per process.
- **Decision tables:** that library doesn't cover DMN. `DecisionCoverage` records which rules matched and compares them with the rules in the file.

**Evidence.** Each gate was run with too few tests and failed. For the two model gates, `CoverageGateTest` repeats that on every build.

**Consequences.** We carry two workarounds, both in `ProcessTestEngine`:
- Version 1.0.0 of the library crashes on any compensation event, because it rejects null arguments the engine passes.
- Operaton's assertions keep using the first engine they see on a thread. The wrapper points them at the right one before each test.
- End-to-end tests don't wait for deadlines. The `e2e` profile of the backend lets them fire one timer of one case, so tests can still run side by side. `ApplicationIT` checks that this is refused in every other setup.
