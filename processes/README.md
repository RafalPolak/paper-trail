# Process models

Files in `bpmn/` and `dmn/` are packaged into the backend and deployed when it starts.

## Before you draw

Use [Camunda Modeler](https://camunda.com/download/modeler/) **5.40 or newer** and create diagrams for **Camunda 7**. Operaton can't run Camunda 8 files.

Our files are made for Camunda 7.24. A Modeler before 5.35 doesn't know that version and refuses to open them: "An unknown execution platform (Camunda Platform 7.24.0) was detected". Nothing is wrong with the file then, only the Modeler is too old.

## Rules

The first group is checked by `npm run lint`. The backend refuses to start if a history time to live is missing.

**Checked automatically**
- Standard BPMN rules: labels, no implicit splits, no overlapping or disconnected elements.
- Meaningful IDs. `Activity_0x1y2z3` is rejected, `Task_VerifyDocuments` is fine.
- A history time to live on every process.

**Checked in review**
- IDs: processes `pt-<name>`, then `Task_`, `Gateway_`, `Event_` and `Flow_` plus a name in PascalCase.
- Labels: tasks are verb + object, gateways are questions, end events are outcomes.
- A default flow on every exclusive and inclusive split.
- Inclusive gateways only where any mix of branches can be needed, and always as a pair of split and join. For "one of these", use an exclusive gateway.
- End events that conclude a case are terminate end events, so that emails and side tasks don't keep it open.
- Form keys look like `pt:verify-documents`.
- Expressions only call named beans. No scripts.
- Steps with an external side effect, such as sending an email, are marked *Asynchronous before*. On a compensation handler the engine ignores that, so mark the event that triggers it.
- A vote or review by several people starts with all its counters set. Two people who finish at the same moment then collide, and one of them repeats, instead of both missing the result of the other.
- Don't put a task for people inside a loop that runs one after the other. The first one who is busy would keep everybody else waiting. Collect what is left to do, and create all tasks after the loop.
- A step that exists several times in one case has a local variable `topic`. For a multi-instance step, that is the name of its element variable. Input parameters can't read the element variable.
- A status change is an intermediate event with a milestone listener ([ADR-008](../docs/adr/008-milestones.md)).
- Never put an email in front of the event that waits for its answer. Run both in parallel.
- Messages and signals in PascalCase, error and escalation codes in SCREAMING_SNAKE_CASE.
- A compensation throw event sits in the same scope as the task it undoes ([ADR-005](../docs/adr/005-transactions-and-async-jobs.md)).

## Adding a user task

1. Give it a form key such as `pt:verify-identity`, a candidate group, and a due date from the `sla` bean.
2. Add a context and a submission type with that form key to `api/openapi.yaml`.
3. Write a `TaskActionHandler` in the module that owns the case.
4. Write the Angular form and add it to `TASK_FORMS`.

The build fails until all four are in place ([ADR-007](../docs/adr/007-typed-task-actions.md)).

## Commands

| Command | Does |
|---|---|
| `npm run lint` | Checks every model, including the small ones used by backend tests |
| `npm test` | Tests our own lint rules |
| `npm run layout -- file.bpmn` | Generates a layout for a model written by hand, with labels and a separate diagram for each subprocess. **It replaces the existing layout**, so don't use it on diagrams drawn in the Modeler. |
