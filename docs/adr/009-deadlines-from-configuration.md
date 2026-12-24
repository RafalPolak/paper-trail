# ADR-009: Deadlines come from configuration

**Status:** accepted, 2026-12-24

**Decision.** Models never contain a duration. They ask the `sla` bean, for example `${sla.dueDate('enquiryAnswer')}`, which reads `papertrail.sla.*`.

**Consequences.**
- The `demo` profile turns days into minutes without touching a model.
- A changed setting applies to deadlines created from then on. Existing ones keep their date.
- `ModelConsistencyIT` fails when a model uses a deadline that isn't configured.
