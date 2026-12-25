# ADR-008: Milestones keep the case status in step with the process

**Status:** accepted, 2026-12-24

**Decision.** When a process changes the status of a case, the diagram shows it as an intermediate event with a business name, such as *Documents requested*. Its execution listener calls `${milestones.reached(execution, 'AWAITING_DOCUMENTS')}`. The `workflow` module publishes that as an event, and the module that owns the case changes the status and adds a line to the timeline.

**Consequences.**
- Analysts can see in the diagram what applicants see in the app.
- Status and process change in the same transaction. If the page says "send us documents", the process is already waiting for them.
- `PermitApplication` knows which status may follow which. A model that skips a step fails instead of corrupting the case.
- `ModelConsistencyIT` fails when a milestone isn't a known status.
- Some steps are nobody's business but the office's, such as an approval that still needs a second signature. The timeline marks them as internal, and applicants don't get them.
