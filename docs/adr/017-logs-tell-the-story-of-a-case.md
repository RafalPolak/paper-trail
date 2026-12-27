# ADR-017: The log tells the story of a case

**Status:** accepted, 2026-12-27

**Context.** The timeline shows users what happened to a case. Whoever runs the system needs the same story next to the technical details: which request, which background step, which email.

**Decision.** We log in the few places everything passes through, not in every class. `StoredTimeline` repeats each entry of a timeline, `RequestLog` writes one line per request, and the adapters of the engine, the mail server and the file storage write down what they do. Use cases only log what none of these can know, such as an email that isn't sent because the applicant was faster.

**Consequences.**
- Searching the log for the ID of a case shows its whole story, from the first draft to the last email. Each line also names the signed-in user (`user`) and, inside a process step, the case (`businessKey`).
- Lines from the timeline are written after the commit. What was rolled back is not in the log.
- Levels have a meaning:

  | Level | Means | Example |
  |---|---|---|
  | `ERROR` | Somebody has to act | A step is stuck, a request failed unexpectedly |
  | `WARN` | Somebody should look at it | Access refused, an address that doesn't exist, a file that can't be removed |
  | `INFO` | Something changed, or was refused for a reason users understand | Task completed, email sent, fee paid |
  | `DEBUG` | Everything else | Reading requests, stored files |

- **Never in our log lines:** tokens, passwords, query strings, request bodies, names, email addresses, and what people write. A vote on an appeal is secret, so the log only says that somebody voted. An email appears under its key, such as `fee-requested:<case ID>`. Usernames do appear, because the timeline uses them as well.
- The engine's own line about a failed email still contains the address, as described in [ADR-016](016-monitoring-in-our-own-ui.md).
- Tests read the log where it matters: `RequestLogTest`, `TimelineLogIT`, `IncidentAlarmTest` and `RetryOnConflictTest`.
