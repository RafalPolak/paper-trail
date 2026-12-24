# ADR-005: One transaction, async jobs for side effects

**Status:** accepted, 2026-12-24

**Decision.** Domain tables and engine tables live in one PostgreSQL database and take part in the same Spring transaction. Steps with an external side effect are marked *Asynchronous before*, so they run later as a job with retries.

**Evidence.** `EngineIT` shows that a failure after completing a task, or inside a delegate, rolls back both the domain change and the task. A job that keeps failing becomes an incident and can be retried.

**Consequences.**
- No outbox and no distributed transaction.
- A message may be sent twice if the app dies between sending and committing. Senders therefore record what they sent.
- Compensation only reaches tasks in the same scope as the throw event. `WithdrawalProcessTest` covers the shape P5 will use: the withdrawal boundary event, the compensation throw and *Capture fee* all sit at process level.
