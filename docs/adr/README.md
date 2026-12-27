# Architecture decision records

Each record states one decision, why we made it, and what it costs. Written when a decision is first built. The planned list is in [the plan](../PLAN.md#162-adr-backlog).

| ADR | Decision |
|---|---|
| [001](001-embedded-operaton.md) | Embedded Operaton as the process engine |
| [002](002-modular-monolith.md) | Modular monolith with an isolated engine |
| [003](003-backend-is-the-only-entry-point.md) | The backend is the only entry point |
| [004](004-domain-data-stays-out-of-the-engine.md) | Domain data stays out of the engine |
| [005](005-transactions-and-async-jobs.md) | One transaction, async jobs for side effects |
| [006](006-task-inbox.md) | The inbox reads tasks directly from the engine |
| [007](007-typed-task-actions.md) | Every form has a typed action |
| [008](008-milestones.md) | Milestones keep the case status in step with the process |
| [009](009-deadlines-from-configuration.md) | Deadlines come from configuration |
| [010](010-contract-first-api.md) | Contract-first API, generated on every build |
| [011](011-identity-and-authorization.md) | Keycloak for sign-in, authorization in our API |
| [012](012-testing-and-coverage-gates.md) | 95% coverage gates, including models |
| [013](013-docker-compose.md) | One Compose file with three profiles |
| [014](014-camunda-modeler.md) | Camunda Modeler in Camunda 7 mode |
| [015](015-live-diagram-for-staff.md) | Staff see the live diagram in our own UI |
| [016](016-monitoring-in-our-own-ui.md) | Administrators watch the processes in our own UI |
| [017](017-logs-tell-the-story-of-a-case.md) | The log tells the story of a case |
