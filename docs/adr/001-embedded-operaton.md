# ADR-001: Embedded Operaton as the process engine

**Status:** accepted, 2026-12-24

**Context.** Camunda 7 Community has had no updates since October 2025. Camunda 8 is current, but runs as a separate cluster and needs a paid license in production.

**Decision.** Use Operaton 2.2, the Apache-2.0 successor of Camunda 7, embedded in the Spring Boot backend. Its web apps and REST API are not on the classpath.

**Consequences.**
- Domain changes and process changes share one transaction (ADR-005).
- Operaton pairs each release with one Spring Boot version. Upgrade both together, using [its table](https://docs.operaton.org/docs/documentation/user-guide/spring-boot-integration/version-compatibility/). For 2.2.3 that is Spring Boot 4.1.4.
- Flyway owns the engine tables. An engine upgrade adds Operaton's upgrade script as a new migration.
- There is no vendor to call. The engine stays behind one module so it can be replaced (ADR-002).
