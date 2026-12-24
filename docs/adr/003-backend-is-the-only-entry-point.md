# ADR-003: The backend is the only entry point

**Status:** accepted, 2026-12-24

**Decision.** The UI only calls our own API. It never sees engine concepts such as process instances or variables. Operaton's REST API and web apps are not part of the application.

**Consequences.**
- Every action passes our validation and authorization first.
- What users do gets a business meaning: "answer this enquiry", not "complete task 4711 with these variables".
- Engine features that administrators need, such as retrying a failed step, get their own endpoint. Today those are the incidents under `/api/admin`.
