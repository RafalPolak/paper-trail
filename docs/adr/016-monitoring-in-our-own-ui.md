# ADR-016: Administrators watch the processes in our own UI

**Status:** accepted, 2026-12-26

**Decision.** The admin pages show how many instances of each process run, the diagrams of any case, and the steps that are stuck. An administrator can run a stuck step again. Everything goes through two ports, `ProcessMonitor` and `Incidents`. For machines, Actuator offers the two numbers `papertrail.processes.running` and `papertrail.steps.stuck`, and in containers the backend writes one JSON object per log line.

**Consequences.**
- The engine only knows case IDs. Each module that starts processes implements `CaseNames` and turns its IDs into names such as `PT-2026-000001`.
- When a step in a called process fails, the engine also reports an incident for the calling process. That second one can't be retried, so we only list the original.
- Log lines from process steps carry the ID of the case (`businessKey`), the process instance and the step. Search for the case ID to follow a case through all its processes. [ADR-017](017-logs-tell-the-story-of-a-case.md) says what else is in the log.
- A stuck step also raises an alarm in the log, once, as an error (`IncidentAlarm`). The engine itself only warns about each failure.
- Administrators see where a case stands, but not the case file. Two things in the monitor can still name a person: the message of an incident, and the engine's log line about it. Both contain the email address if a mail server refused it, because nobody could fix the problem without it.
- Metrics need an administrator's token. The health check stays public, Compose uses it.
