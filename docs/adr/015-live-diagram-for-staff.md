# ADR-015: Staff see the live diagram in our own UI

**Status:** accepted, 2026-12-25

**Decision.** The case page draws the diagram of every process behind a case with bpmn-js and marks the steps that are done, running or stuck. The backend delivers the BPMN file together with the IDs of those steps, through the port `ProcessViews`. The engine's own web apps stay out of the project.

**Consequences.**
- A running case keeps the version of the process it started with. The backend sends exactly that file, so the markers always fit the diagram.
- The page also names the running steps in words. Nobody has to recognize colors or read BPMN.
- bpmn-js is loaded only when somebody opens a case. Its license requires the small bpmn.io mark in the corner to stay visible.
- Component tests replace bpmn-js, because it needs a real browser. `permit-application.spec.ts` checks the real thing.
- Whole case files are for clerks, department reviewers, case officers, supervisors and the appeals board with its chair (`CaseStaffOnly`). Inspectors and engineers see what their task needs.
