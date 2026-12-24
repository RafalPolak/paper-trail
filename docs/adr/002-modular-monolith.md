# ADR-002: Modular monolith with an isolated engine

**Status:** accepted, 2026-12-24

**Decision.** One deployable backend, split into Spring Modulith modules. Only the `workflow` module and packages named `adapter.in.workflow` may use engine classes.

**Consequences.** `ArchitectureTest` fails the build when a module reaches into another one's internals or when engine classes leak out. The generated API contract is the one module open to all others.
