# ADR-007: Every form has a typed action

**Status:** accepted, 2026-12-24

**Decision.** `POST /api/tasks/{id}/completion` accepts one type of submission per form key. A `TaskActionHandler` in the module that owns the case checks the submission, changes the case, and decides which process variables the engine gets.

**Consequences.**
- Users can't set process variables, not even with a hand-made request.
- A new form touches four places: the BPMN file, `openapi.yaml`, a handler and an Angular component. Forgetting one fails the build:
  - `ModelConsistencyIT` compares form keys in the BPMN files, the handlers and the API contract.
  - The Angular registry `TASK_FORMS` doesn't compile when a form from the contract is missing.
- Some tasks belong to one person, such as recording the findings of one's own visit. They have no candidate group, so giving them back is refused. Otherwise nobody would ever find them again.
- A step can exist several times in one case, such as one review per department. A local variable called `topic` tells them apart, and handlers find it in the `WorkItem`.
