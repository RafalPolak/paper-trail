# ADR-005: One transaction, async jobs for side effects

**Status:** accepted, 2026-12-24

**Decision.** Domain tables and engine tables live in one PostgreSQL database and take part in the same Spring transaction. Steps with an external side effect are marked *Asynchronous before*, so they run later as a job with retries.

**Evidence.** `EngineIT` shows that a failure after completing a task, or inside a delegate, rolls back both the domain change and the task. A job that keeps failing becomes an incident and can be retried.

**Consequences.**
- No outbox and no distributed transaction.
- A message may be sent twice if the app dies between sending and committing. Senders therefore record what they sent.
- Compensation only reaches tasks in the same scope as the throw event. In P5, the withdrawal, the event *Return fee* and *Book fee* all sit at process level.
- A process never waits for an email before it can receive the answer to it. `pt-document-check` asks the applicant and waits for documents side by side, and a terminate end event drops an email that is still stuck when the check is over.
- The engine stores times without a zone, so the backend always runs in UTC. `PaperTrailApplication` sets that itself.
- The engine ignores *Asynchronous before* on compensation handlers. A refund marked that way would still run inside the applicant's request. The event that triggers the compensation is asynchronous instead, and `ModelConsistencyIT` checks that.
- When an applicant pays, the payment provider is called last, after the case and the process have changed. If anything fails before that, no money moves.
- A background job and a person can change the same process at the same moment, for example when an applicant pays while the email about the fee is being sent. One of the two then fails. Jobs repeat themselves. For people, `@RetryOnConflict` repeats the whole transaction, so they don't notice. `ArchitectureTest` fails when an action on a running process lacks it. The engine reports such conflicts in two ways, and `EngineUser` translates both.
- The same goes for things that may exist only once, such as a profile or the document of one round. After a double click, both requests try to create it, and the database refuses the second one. `@RetryOnConflict` repeats that one as well, so it finds what the first one created. `LostRace` decides which failures are worth a second try.
- A failing email has two meanings. If the mail server is down, the job tries again and becomes an incident. If the server doesn't know the address, trying again is useless. `Notifications` then throws `UndeliverableException` without spoiling the transaction, and `pt-permit-renewal-reminders` turns it into a BPMN error that leads to a task for clerks.
