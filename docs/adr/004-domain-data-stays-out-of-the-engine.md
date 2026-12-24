# ADR-004: Domain data stays out of the engine

**Status:** accepted, 2026-12-24

**Decision.** Business data lives in our own tables. A process instance knows its case only by the business key, which is the ID of the case. Process variables hold nothing but values that decide how the process continues.

**Consequences.**
- Business data can be queried, validated and migrated like in any other application.
- Delegates and task handlers load the case by its business key. `pt-enquiry` needs no variables at all.
- Domain tables never refer to engine tables, so an engine upgrade can't break them.
