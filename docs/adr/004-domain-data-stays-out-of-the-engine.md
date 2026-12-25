# ADR-004: Domain data stays out of the engine

**Status:** accepted, 2026-12-24

**Decision.** Business data lives in our own tables. A process instance knows its case only by the business key, which is the ID of the case. Process variables hold nothing but values that decide how the process continues.

**Consequences.**
- Business data can be queried, validated and migrated like in any other application.
- Delegates and task handlers load the case by its business key. `pt-enquiry` needs no variables at all.
- Domain tables never refer to engine tables, so an engine upgrade can't break them.
- When a process starts, it gets copies of the few values its decision tables need, such as the region and the estimated cost. They can't get old, because a submitted project never changes.
- Results stay with the case as well. `pt-site-inspection` returns nothing: whoever decides later reads the visits.
- `pt-appeal` is the exception to "returns nothing". The main process has to continue in different ways, so it gets the outcome, and only that.
