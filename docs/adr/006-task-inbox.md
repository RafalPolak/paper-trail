# ADR-006: The inbox reads tasks directly from the engine

**Status:** accepted, 2026-12-24

**Decision.** The `TaskInbox` port queries the engine for tasks, then adds a reference and a title from the domain. Each page takes a handful of queries, however many tasks it shows.

**Consequences.**
- The inbox is always current, and there is no copy to keep in step.
- A task is visible to its candidate groups and to the person who claimed it. Everyone else gets "not found", so they can't even tell that it exists.
- Sorting works by what the engine knows, such as the deadline. Sorting by domain data would need a view of our own.
- The UI refreshes every 15 seconds. Server push can come later without changing the port.
- A task is normally about the case of its process. A process that works on many cases, such as the renewal reminders, says which one through `TaskActionHandler.caseOf`.
