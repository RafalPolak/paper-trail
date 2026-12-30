# Paper Trail: Implementation Plan

> **Status:** v2 of the plan (2026-12-24). Engine decided: **Operaton**. **All phases are done** and released as [version 1.0.0](../CHANGELOG.md) on 2026-12-30.
> **Scope:** A Java/Spring Boot + Angular application that runs 7 BPMN processes and 3 DMN models on Operaton, the open-source fork of Camunda 7, embedded in our backend. Models are drawn in Camunda Modeler. All human work happens in our own UI.
> Items marked **[Check]** were proven with a small prototype in Phase 0. [§13](#13-phase-0-checks) has the results.

### What changed from v1 (Camunda 8)

| Area | v1 | v2 | Reason |
|---|---|---|---|
| Engine | Remote Camunda 8 cluster | Operaton 2.2 embedded in the backend | Your decision. Apache-2.0, free in production. |
| Consistency | Outbox + idempotent remote workers | **One shared database transaction** for domain and engine | An embedded engine makes this possible, and it removes a lot of code |
| Service tasks | Remote job workers | Spring beans (`JavaDelegate`), async where they have side effects | Embedded engine |
| Expressions | FEEL everywhere | JUEL in BPMN, FEEL in DMN | Operaton |
| Inbox | Search API with a short lag | `TaskService` queries, always current | Same database |
| P5 withdrawal | Process-level event subprocess | Message boundary on an *Assess application* subprocess | Operaton compensation only reaches activities in the current scope |
| P5 appeal | Could be appealed again after a remand | **One appeal per application** | v1 allowed an endless appeal loop |
| P6 | – | Applicant can withdraw an appeal | Keeps an interrupting event subprocess in the set |
| DMN | `PRIORITY` hit policy | `FIRST` | Operaton supports UNIQUE, FIRST, ANY, RULE ORDER and COLLECT only |
| PostgreSQL | 17 | 16 | Newest version on Operaton's supported list |
| Docker | 5 infrastructure and app services + Camunda | Same, without the Camunda container | The engine runs inside the backend |

---

## Table of contents

1. [Goals and non-goals](#1-goals-and-non-goals)
2. [Key decisions at a glance](#2-key-decisions-at-a-glance)
3. [Domain, personas and roles](#3-domain-personas-and-roles)
4. [Process catalogue (P1–P7)](#4-process-catalogue-p1p7)
5. [Architecture](#5-architecture)
6. [Frontend design](#6-frontend-design)
7. [API contract](#7-api-contract)
8. [Data model](#8-data-model)
9. [BPMN/DMN modeling conventions](#9-bpmndmn-modeling-conventions)
10. [Testing strategy and coverage gates](#10-testing-strategy-and-coverage-gates)
11. [Repository layout, Docker Compose, local dev, CI](#11-repository-layout-docker-compose-local-dev-ci)
12. [Delivery plan (phases)](#12-delivery-plan-phases)
13. [Phase 0 checks](#13-phase-0-checks)
14. [Risks and mitigations](#14-risks-and-mitigations)
15. [Defaults to confirm](#15-defaults-to-confirm)
16. [Appendices: versions, ADR backlog, demo users](#16-appendices)

---

## 1. Goals and non-goals

### Goals

- **7 executable BPMN processes and 3 DMN models**, made for Camunda Modeler and ordered from trivial to complex. Together they cover most of the BPMN elements Operaton can execute (see the [feature matrix](#43-bpmn-feature-coverage-matrix)).
- **Our own UI for all human work.** Users sign in, see an inbox, claim tasks and fill in task-specific forms, and their actions move the process forward. Applicants submit, upload, pay (simulated), withdraw and appeal in the same app.
- **Our own process visibility.** Case pages and an admin monitor show the live BPMN diagram (bpmn-js) with active and completed steps, incidents and retry.
- **Solid engineering patterns:** modular monolith, hexagonal modules, an isolated engine, clear transaction boundaries, app-level authorization, observability.
- **Coverage of at least 95%**, enforced in CI, for backend code, frontend code and the **BPMN/DMN models** themselves.
- **One-command environment:** `docker compose --profile demo up -d` starts the full stack with demo users and data.

### Non-goals (for now)

- Production deployment (Kubernetes), high availability, backups.
- Real payments and real email. Payments are simulated, and email goes to Mailpit, a local mail catcher.
- Operaton's own web apps (Cockpit, Tasklist, Admin) and its REST API. They are **not on the classpath**, so no engine endpoint is exposed.
- Migrating running process instances between BPMN versions.
- Multi-tenancy, mobile apps, more than one UI language.

---

## 2. Key decisions at a glance

| # | Decision | Choice | Why | ADR |
|---|---|---|---|---|
| D1 | Process engine | **Operaton 2.2.x, embedded** through `operaton-bpm-spring-boot-starter` | Maintained successor of Camunda 7, supports Spring Boot 4 | ADR-001 |
| D2 | Licensing | Apache-2.0 | Free in production, same license as this repository | ADR-001 |
| D3 | Backend shape | **Modular monolith** (Spring Modulith), hexagonal layering inside each module | One deployable unit, enforced boundaries, cheap to test | ADR-002 |
| D4 | UI ↔ engine | The **UI only knows our API**, never the engine | Validation, authorization and a stable contract | ADR-003 |
| D5 | Data ownership | **Domain tables own business data.** Process variables carry only routing values. | Avoids using process variables as a database | ADR-004 |
| D6 | Consistency | Domain and engine tables share **one PostgreSQL database and one transaction**. External side effects run in **async jobs**. | A task completion either fully happens or fully rolls back | ADR-005 |
| D7 | Task inbox | `TaskService` queries behind a `TaskInbox` port, enriched with domain data through the **business key** | Always current, no extra read model | ADR-006 |
| D8 | Completing tasks | **Typed task actions keyed by `formKey`.** The UI never sends raw process variables. | Strong validation, Strategy + Registry pattern | ADR-007 |
| D9 | Case status and timeline | **Milestone events** in the diagrams with execution listeners | Visible in the diagram, testable | ADR-008 |
| D10 | Deadlines | An `sla` bean reads durations from configuration | 14 days normally, minutes in the demo, same BPMN | ADR-009 |
| D11 | API | **Spec-first OpenAPI**, generating Spring interfaces and the Angular client. Errors use RFC 9457. | Frontend and backend stay in sync | ADR-010 |
| D12 | Identity | **Keycloak** (OIDC). Roles control API access, groups control task routing. | Standard and realistic, runs in Docker | ADR-011 |
| D13 | Testing | JUnit, Operaton Assert, BPMN coverage extension, Testcontainers, Vitest, Playwright | Fast process tests on in-memory H2, no Docker needed for them | ADR-012 |
| D14 | Packaging | **Docker Compose with profiles** (`infra`, `demo`, `e2e`) | One command each for dev, demo and CI | ADR-013 |
| D15 | Modeling tool | **Camunda Modeler** in Camunda 7 mode (`camunda:` namespace) | Operaton accepts both `camunda:` and `operaton:`. Operaton Modeler has no release yet. | ADR-014 |

---

## 3. Domain, personas and roles

**Domain:** a fictional municipal permit office. Citizens apply for building and renovation permits. Each application goes through fee payment, **document check**, departmental reviews, **inspector visit**, **approval or rejection**, and optionally an **appeal**. Supporting processes cover enquiries, applicant verification and renewal reminders.

| Persona | Keycloak role | Candidate group(s) | Does |
|---|---|---|---|
| Applicant | `APPLICANT` | – | Registers, asks questions, submits applications, uploads and resubmits documents, pays, withdraws, appeals |
| Clerk | `CLERK` | `clerks` | Answers enquiries, verifies identity, checks documents and appeal admissibility, phones permit holders |
| Inspector | `INSPECTOR` | `inspectors-north`, `inspectors-south` | Schedules and performs site inspections |
| Structural engineer | `ENGINEER` | `engineers` | Reviews structural concerns |
| Department reviewer | `DEPT_REVIEWER` | `dept-fire`, `dept-environment`, `dept-heritage` | Departmental reviews |
| Case officer | `CASE_OFFICER` | `case-officers` | Decides applications |
| Supervisor | `SUPERVISOR` | `supervisors` | Signs off high-risk approvals, reassigns inspections, reviews overdue cases, assesses moratoriums |
| Appeals board member | `APPEALS_BOARD` | assigned individually | Votes on appeals |
| Appeals chair | `APPEALS_CHAIR` | `appeals-chair` | Decides when voting times out |
| Admin | `ADMIN` | – | Process monitor, incident retry, moratorium broadcast, on-demand renewal scan |

---

## 4. Process catalogue (P1–P7)

### 4.1 Overview

| ID | BPMN process id | Name | Level | Started by | Highlights |
|---|---|---|---|---|---|
| P1 | `pt-enquiry` | General enquiry | 1 – trivial | Applicant | First end-to-end slice: user task + service task |
| P2 | `pt-applicant-verification` | Applicant verification | 2 – simple | Profile completed | Exclusive split/join, default flow, several outcomes |
| P3 | `pt-document-check` | Document check *(reusable)* | 3 – moderate | Call activity from P5 | Loop, event-based gateway, message + timer, error end, reminder |
| P4 | `pt-site-inspection` | Inspector visit *(reusable)* | 4 – advanced | Call activity from P5 | DMN, dynamic assignment, date timer, escalation, inclusive gateway |
| P5 | `pt-permit-application` | Permit application *(orchestrator)* | 5 – complex | Message start on submit | Call activities, parallel + multi-instance, compensation, event subprocesses, signal, terminate |
| P6 | `pt-appeal` | Appeal | 4 – advanced | Call activity from P5 | Voting that ends early on a majority, DMN, chair fallback, withdrawal |
| P7 | `pt-permit-renewal-reminders` | Renewal reminders | 3 – moderate | Daily timer or admin | Two start events, sequential multi-instance subprocess, BPMN error |

DMN models: `application-classification.dmn` (three linked decisions), `inspector-assignment.dmn`, `appeal-outcome.dmn`.

### 4.2 How the processes relate

```mermaid
flowchart LR
  P1["P1 General enquiry"]
  P2["P2 Applicant verification"] -. "verified applicant may submit" .-> P5
  P5["P5 Permit application"] -->|call activity| P3["P3 Document check"]
  P5 -->|call activity| P4["P4 Site inspection"]
  P5 -->|call activity| P6["P6 Appeal"]
  P3 -. "error DOCS_INCOMPLETE" .-> P5
  P4 -. "escalation INSPECTION_OVERDUE" .-> P5
  P7["P7 Renewal reminders"] -. "reads issued permits" .-> DB[("Domain tables")]
```

### 4.3 BPMN feature coverage matrix

| BPMN feature | P1 | P2 | P3 | P4 | P5 | P6 | P7 |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| None start event | ✔ | ✔ | ✔ | ✔ | | ✔ | |
| Message start event | | | | | ✔ | | ✔ |
| Timer start event (cron), several start events | | | | | | | ✔ |
| User task (group, due date, form key) | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ |
| Dynamic candidate group or assignee | | | | ✔ | ✔ | ✔ | |
| Service task (Spring delegate) | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ |
| Async continuation, retries, incidents | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ |
| Business rule task (DMN) | | | | ✔ | ✔ | ✔ | |
| Exclusive gateway (default flow) | | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ |
| Parallel gateway | | | ✔ | ✔ | ✔ | | |
| Inclusive gateway (split + join) | | | | ✔ | | | |
| Event-based gateway | | | ✔ | | ✔ | | |
| Intermediate message catch | | | ✔ | | ✔ | | |
| Receive task | | | | ✔ | ✔ | | |
| Intermediate timer (duration / date) | | | ✔ | ✔ | ✔ | | |
| Boundary timer, interrupting | | | | ✔ | ✔ | ✔ | |
| Boundary timer, non-interrupting | | | ✔ | ✔ | | | |
| Boundary message, interrupting | | | | | ✔ | | |
| Error end event | | | ✔ | | | | |
| Boundary error | | | | | ✔ | | ✔ |
| BPMN error thrown from code | | | | | | | ✔ |
| Escalation (thrown in child, caught in parent) | | | | ✔ | ✔ | | |
| Call activity | | | | | ✔ | | |
| Embedded subprocess | | | | | ✔ | | ✔ |
| Multi-instance parallel | | | | | ✔ | ✔ | ✔ |
| Multi-instance completion condition | | | | | | ✔ | |
| Multi-instance sequential | | | | | | | ✔ |
| Event subprocess, interrupting (message) | | | | | | ✔ | |
| Event subprocess, non-interrupting (timer, signal) | | | | | ✔ | | |
| Signal broadcast | | | | | ✔ | | |
| Compensation (boundary + throw) | | | | | ✔ | | |
| Terminate end event | | | ✔ | ✔ | ✔ | | |
| Loops | | | ✔ | ✔ | ✔ | | |
| Execution listeners (milestones) | | | ✔ | ✔ | ✔ | ✔ | |

### 4.4 Process specifications

Each spec gives the trigger, the flow and the **test scenarios needed to cover every path**. Service tasks point to Spring beans (`${captureFee}`). Form keys use the `pt:<task>` scheme. *(async)* marks a service task that runs in its own transaction with retries ([§5.4](#54-transactions-and-consistency-adr-005)). The business key is the application ID for P3–P6, and child processes inherit it.

#### P1: General enquiry (`pt-enquiry`), level 1

- **Purpose:** proves the whole chain (UI → API → engine → inbox → form → delegate → email) on the simplest process.
- **Trigger:** `POST /api/enquiries` saves the enquiry and starts the process in the same transaction.
- **Flow:** Start → **User** *Answer enquiry* (`clerks`, `pt:answer-enquiry`, due `${sla.dueDate('enquiryAnswer')}`) → **Service** *Send answer* (async) → End "Enquiry answered".
- **Tests:** happy path. Integration: mail failure → retries → incident → retry from the admin API succeeds.

#### P2: Applicant verification (`pt-applicant-verification`), level 2

- **Trigger:** the applicant completes their profile. Only verified applicants can submit an application.
- **Flow:** Start → **Service** *Automated pre-check* (→ `riskScore`, `duplicateSuspected`) → **Exclusive** "Manual check needed?" (`${riskScore >= 30 or duplicateSuspected}`, default: no) → yes: **User** *Verify identity* (`clerks`, `pt:verify-identity`) → **Exclusive** "Verified?" → yes: joins the automatic path → **Service** *Activate applicant* → End "Applicant verified". No: **Service** *Notify rejection* (async) → End "Applicant rejected".
- **Pre-check:** another name than in the account (30), under 18 (40), rejected before (30), driving licence (10). The same document, or the same name and date of birth, on another profile counts as a possible duplicate.
- **After a rejection** the applicant can correct the details and send them again, which starts a new process instance for the same profile.
- **Tests:** automatic approval; manual approval; manual rejection; both reasons for a manual check.

#### P3: Document check (`pt-document-check`), level 3, reusable

- **Raises:** BPMN error `DOCS_INCOMPLETE`.
- **Flow:**
  1. Start → milestone `IN_DOCUMENT_CHECK` → **Service** *Automated screening* (which required documents are missing). File type and size are checked during the upload.
  2. **User** *Verify documents* (`clerks`, `pt:verify-documents`). **Non-interrupting boundary timer** `documentCheck` → **Service** *Remind clerks* (async) → end. The task stays open.
  3. **Exclusive** "Documents complete?" → yes → **Terminate end** "Documents complete".
  4. No → **Exclusive** "Another try left?" → no → **Error end** `DOCS_INCOMPLETE`.
  5. Yes → milestone `AWAITING_DOCUMENTS` → **Parallel split**:
     - **Service** *Ask applicant for documents* (async) → end.
     - **Event-based gateway**: **Message** `DocumentsResubmitted` → back to screening. **Timer** `documentResubmission` → **Error end** `DOCS_INCOMPLETE`.
- **Why the email runs next to the waiting:** v2 of this plan sent it first. With a broken mail server, applicants would have been asked for documents that the process couldn't receive yet. The terminate end makes sure that a stuck email never holds up a finished check.
- **Tests:** complete first time; one resubmission then complete; resubmission deadline passes; no resubmissions left; reminder fires and the task is still open; the email is never sent and the case still finishes.

#### P4: Inspector visit (`pt-site-inspection`), level 4, reusable

- **Input:** `region`, `riskLevel`. **Raises:** escalation `INSPECTION_OVERDUE`. The result stays with the case, where the case officer reads it.
- **Flow:**
  1. Start → **Business rule** *Assign inspection team* (`inspector-assignment`, UNIQUE: region × risk level → `inspectorGroup`, `priority`) → milestone `AWAITING_INSPECTION`.
  2. **User** *Schedule visit* (candidate group `${inspectorGroup}`, `pt:schedule-inspection`). Whoever sets the date makes the visit.
     - **Non-interrupting boundary timer** `scheduleWarning` → **Escalation throw** `INSPECTION_OVERDUE` → end. P5 catches it.
     - **Interrupting boundary timer** `scheduleDeadline` → **User** *Reassign inspection* (`supervisors`, `pt:reassign-inspection`) → back to *Schedule visit*.
  3. **Parallel split:** **Service** *Announce visit to applicant* (async) → end. **Intermediate timer (date)** `${visitAt}` → **User** *Record findings* (assignee `${inspector}`, `pt:record-inspection`).
  4. **Inclusive split:** structural concern → **User** *Review structure* (`engineers`, `pt:structural-review`). An engineer who finds it unsafe overrules the inspector. Safety hazard → **Service** *Notify fire department* (async). The case waits for this one on purpose. Default: nobody. Then an **inclusive join**.
  5. **Exclusive** result:
     - Pass → **Terminate end** "Inspection passed".
     - Fail → **Terminate end** "Inspection failed".
     - Can be repaired → milestone `AWAITING_REMEDIATION` → **Parallel split:** **Service** *Ask applicant for repairs* (async) → end. **Receive task** `RemediationCompleted` → back to the milestone in step 1. **Interrupting boundary timer** `remediation` → **Terminate end** "Not repaired in time".
- **Tests:** pass on first visit; deadline → reassign → pass; overdue escalation while the task stays open; inclusive gateway with both branches, each branch alone, and the default; remediation → second visit → pass; remediation deadline passes; outright fail; an engineer overrules the inspector; emails are never sent and the case still finishes.

#### P5: Permit application (`pt-permit-application`), level 5, orchestrator

- **Trigger:** `POST /api/applications/{id}/submit` moves the application from `DRAFT` to `SUBMITTED` and correlates the **message start** `PermitApplicationSubmitted` in one transaction. A second submit fails the status check, so the process can't start twice.
- **Main flow:**
  1. Message start. The application is already `SUBMITTED`.
  2. **Business rule** *Classify application* and **Business rule** *Determine required reviews*, both from `application-classification`, then **Service** *Record risk and fee*:
     - `risk-level` (FIRST): permit type, estimated cost, heritage and flood zone → `LOW`/`MEDIUM`/`HIGH`
     - `application-terms` (UNIQUE, uses `risk-level`) → `riskLevel`, `fee`, `requiresInspection` (not for low risk)
     - `required-reviews` (COLLECT, uses `risk-level`) → list such as `fire`, `heritage`
  3. Milestone `AWAITING_PAYMENT` → **Parallel split:** **Service** *Ask applicant for fee* (async) → end. **Receive task** `FeePaid`:
     - **Interrupting boundary timer** `payment` → milestone `CANCELLED_UNPAID` → **Service** *Notify applicant of cancellation* (async) → **Terminate end** "Cancelled, not paid".
     - **Interrupting boundary message** `ApplicationWithdrawn` → same way out as in step 5. Nothing to refund yet.
  4. **Service** *Book fee* with a **compensation boundary** → *Refund fee*.
  5. **Embedded subprocess** *Assess application*:
     - **Call activity** *Document check* (P3) → milestone `IN_REVIEW`.
     - **Parallel split.** Branch A: **multi-instance parallel user task** *Departmental review* over the required reviews (candidate group `dept-${topic}`, `pt:departmental-review`). Branch B: **Exclusive** "Site inspection needed?" → **Call activity** *Site inspection* (P4), with a **non-interrupting escalation boundary** `INSPECTION_OVERDUE` → **Service** *Notify applicant of delay* (async, once for every wait for an inspector) → milestone `IN_REVIEW`. **Parallel join.**
     - **Boundary error** `DOCS_INCOMPLETE` on the subprocess → milestone `REJECTED_INCOMPLETE` → **Service** *Notify applicant of missing documents* (async) → **Terminate end** "Documents never arrived".
     - **Interrupting boundary message** `ApplicationWithdrawn` on the subprocess → milestone `WITHDRAWN` → **Compensation throw** *Return fee* (async, runs *Refund fee*) → **Service** *Confirm withdrawal* (async) → **Terminate end** "Withdrawn". Running child processes are cancelled.
  6. Milestone `AWAITING_DECISION` → **User** *Decide application* (`case-officers`, `pt:decide-application`). From here on, withdrawal is no longer possible.
  7. **Exclusive** "Second signature needed?" → yes, for approvals of high-risk projects: **User** *Sign off approval* (`supervisors`, `pt:supervisor-signoff`). The signer must not be the person who decided. Until then, the applicant doesn't see the decision.
  8. **Exclusive** "Approved?"
     - Yes → **Service** *Issue permit* → milestone `APPROVED` → **Service** *Send permit to applicant* (async) → **Terminate end** "Permit issued".
     - No → milestone `REJECTED` → **Exclusive** "Appeal still possible?"
       - Yes → **Parallel split:** **Service** *Notify applicant of rejection* (async) → end. **Event-based gateway**:
         - **Message** `AppealFiled` → **Call activity** *Appeal* (P6, returns `appealOutcome`) → **Exclusive** result: `UPHELD` → *Issue permit*. `REMANDED` → **Parallel split:** **Service** *Tell applicant we decide again* (async) → end, and back to step 6. Everything else → final.
         - **Timer** `appealWindow` → final.
       - No, after a second decision → final.
     - Final: milestone `REJECTED_FINAL` → **Service** *Notify applicant of final rejection* (async, does nothing if nobody appealed) → **Terminate end** "Rejected for good".
- **Event subprocesses (non-interrupting):**
  - **Timer** `caseSla` → **User** *Review overdue case* (`supervisors`, `pt:review-overdue-case`).
  - **Signal** `MoratoriumDeclared` → **User** *Assess moratorium* (`supervisors`, `pt:assess-moratorium`, async before). The admin broadcasts it to all open cases.
  - Both write a note into the case file. Whoever decides the application sees it.
- **Why terminate ends:** a side task from an event subprocess may still be open when the case is decided. A normal end event would leave the instance running until someone closes that task. The terminate end closes everything.
- **Why withdrawal is a boundary event:** Operaton compensates activities in the *current scope*, and the docs don't promise that a throw inside an event subprocess reaches the main process. Here *Book fee* and the throw event sit in the same scope, which is the documented case.
- **Tests (child processes stubbed):** low risk, no inspection → issued; high risk → sign-off approved; high risk → sign-off refused; rejected → appeal window passes; appeal `UPHELD`, `REMANDED` → approved, `REMANDED` → rejected again (no second appeal), `DISMISSED`; payment deadline; withdrawal before payment (no refund); withdrawal during assessment (refund, children cancelled); documents incomplete; inspection overdue; 0, 1 and 3 departments; overdue-case task closed by the terminate end; moratorium task.

```mermaid
flowchart LR
  S(("Submitted")) --> C["Classify (DMN)"] --> FP["Wait for fee"] --> CF["Book fee"]
  FP -->|deadline| X1(("Cancelled"))
  FP -->|withdrawn| W["Confirm withdrawal"] --> X3(("Withdrawn"))
  CF -. compensation .-> RF["Refund fee"]
  CF --> DC
  subgraph ASSESS["Assess application (subprocess)"]
    DC[["Document check P3"]] --> PS{"+"}
    PS --> MI["Dept reviews x N"] --> PJ{"+"}
    PS --> IQ{"Inspect?"} -->|yes| SI[["Site inspection P4"]] --> PJ
    IQ -->|no| PJ
  end
  ASSESS -->|DOCS_INCOMPLETE| X2(("Rejected: documents"))
  ASSESS -->|withdrawn| RC["Compensate fee"] --> W
  PJ --> D["Decide"] --> HR{"High-risk approval?"}
  HR -->|yes| SO["Supervisor sign-off"] --> F{"Approved?"}
  HR -->|no| F
  F -->|yes| IP["Issue permit"] --> E1(("Permit issued"))
  F -->|no| AV{"Appeal available?"}
  AV -->|no| E2(("Rejected, final"))
  AV -->|yes| EG{{"Appeal or deadline"}}
  EG -->|appeal filed| AP[["Appeal P6"]] -->|upheld| IP
  AP -->|remanded| D
  AP -->|dismissed| E2
  EG -->|deadline| E2
```

#### P6: Appeal (`pt-appeal`), level 4

- **Output:** `appealOutcome` (`UPHELD`, `DISMISSED`, `REMANDED`, `INADMISSIBLE`, `WITHDRAWN`).
- **Flow:**
  1. Start → milestone `IN_APPEAL` → **User** *Check admissibility* (`clerks`, `pt:appeal-admissibility`) → **Exclusive** "Admissible?" → no → join.
  2. Yes → **Service** *Assemble panel*: three board members who take turns, **excluding anyone who decided or signed off the application**.
  3. **Multi-instance parallel user task** *Cast vote* (assignee `${member}`, `pt:panel-vote`). Everyone votes to uphold, dismiss or send back. **Completion condition** `${majority}`: as soon as two votes agree, the remaining vote task is cancelled.
     - **Interrupting boundary timer** `voting` → **User** *Decide as chair* (`appeals-chair`, `pt:chair-decision`) → join.
  4. **Business rule** *Count votes* (`appeal-outcome`, FIRST: vote counts → outcome) → **Exclusive join** → **Service** *Record outcome* → End.
- **Interrupting event subprocess:** **Message** `AppealWithdrawn` → **Service** *Record withdrawal* → End.
- **Letters:** all of them are sent by P5, next to or after the appeal, so that a broken mail server never blocks a decision.
- **Tests:** inadmissible; two votes to uphold (third task cancelled); majority to dismiss; split vote → remanded; voting deadline → chair decides; appeal withdrawn during voting; two votes at the same moment.

#### P7: Renewal reminders (`pt-permit-renewal-reminders`), level 3

- **Triggers:** **timer start** (every morning at 5:00 UTC, which is 6:00 or 7:00 in the office) and **message start** `RenewalScanRequested` (the admin's "Search now" button).
- **Flow:**
  1. Both starts join → **Service** *Find expiring permits*: those that end within `papertrail.renewals.remind-before` and whose holders got no reminder yet → **Exclusive** "Any permits?" → no → End "Nothing to do".
  2. Yes → **Sequential multi-instance subprocess** *Remind permit holder*: **Service** *Send reminder* (async) → end. If the mail server doesn't know the address, the delegate throws the **BPMN error** `REMINDER_UNDELIVERABLE` → **boundary error** → **Service** *Put holder on the list* → end.
  3. **Multi-instance parallel user task** *Contact permit holder* (`clerks`, `pt:contact-holder`) for everybody on the list → **Service** *Record summary* → End.
- **Why contacting comes after the loop:** inside, one unreachable holder would keep all others waiting until a clerk has time.
- **Tests:** nothing expiring; three delivered; two undeliverable → tasks after the last email; started by the admin; started by the timer; a broken mail server creates no work for clerks; two scans at the same time send one email.

---

## 5. Architecture

### 5.1 Containers (C4 level 2)

```mermaid
flowchart TB
  user(["Applicants and staff (browser)"]) --> web["nginx: Angular SPA + /api proxy"]
  user -->|"login (OIDC, PKCE)"| kc["Keycloak"]
  subgraph api["Spring Boot backend (modular monolith)"]
    dom["Domain modules"] <--> eng["Operaton engine (embedded) + job executor"]
  end
  web -->|"/api/** (JWT)"| api
  api -->|"public keys"| kc
  api -->|"one transaction"| db[("PostgreSQL: domain tables + ACT_* engine tables")]
  api -->|"SMTP"| mail["Mailpit"]
```

### 5.2 Backend modules (Spring Modulith, base package `io.papertrail`)

| Module | Responsibility |
|---|---|
| `shared` | IDs, clock, error model |
| `identity` | Sign-in, roles, candidate groups, current user |
| `api` | The generated API contract, open to all modules |
| `workflow` | **Isolates the engine:** ports to start processes, correlate messages, send signals and query or complete tasks; the `sla` and `milestones` beans; process monitoring; engine configuration |
| `tasks` | Inbox API (list, claim, unclaim, complete), task access policy, the action registry keyed by `formKey` |
| `enquiry`, `applicant` | P1, P2 |
| `permit` | The `PermitApplication` aggregate and P5 |
| `documents` | Upload, storage port with a filesystem adapter, P3 |
| `inspection`, `appeal`, `renewal` | P4, P6, P7 |
| `payment` | The fee, with a **simulated** payment gateway behind a port |
| `review` | Departmental reviews |
| `cases` | Case files and diagrams for staff, notes by supervisors, moratoriums |
| `notification` | Email templates and sending, with a log that prevents duplicates |
| `timeline` | Case history fed by domain events |
| `monitoring` | Admin API: instances, incidents and retry. Metrics. Other modules tell it the names of their cases (`CaseNames`). |

Inside each domain module:

```
permit/                    types other modules may use
  domain/                  aggregate, value objects, status rules (no Spring, no engine)
  application/             use cases and outbound ports
  adapter/in/web/          REST controllers (implement the generated interfaces)
  adapter/in/workflow/     delegates and task action handlers (thin: map → use case)
  adapter/out/persistence/ JPA entities and repositories
```

Spring Modulith's `verify()` and ArchUnit enforce the boundaries. Engine classes (`org.operaton.*`) are allowed only in `workflow` and in `adapter/in/workflow`.

### 5.3 Integration rules

1. **The UI only calls our API.** Authorization lives in our backend. The engine's own authorization stays off, but the current user is passed to it so the engine history shows who did what.
2. **There is no "complete with variables" endpoint.** Each user task has a typed action, and the backend decides which variables reach the engine.
3. **Process variables stay small:** routing values and the lists used by multi-instance. Lists are stored as JSON, never as serialized Java objects. **[Check]**
4. **Call activities map inputs and outputs explicitly** and pass the business key on.
5. **Domain status guards every action.** Documents can only be resubmitted in `AWAITING_DOCUMENTS`. The status and the engine's message subscription are committed together, so they can't disagree.
6. **Never deploy models supplied by users.** BPMN expressions can call code.

### 5.4 Transactions and consistency (ADR-005)

| Situation | What happens | If it fails |
|---|---|---|
| **A user completes a task** | One transaction: access check → domain change → complete the task → the process advances to its next waiting point | Everything rolls back. The user sees an error and the task is unchanged. |
| **An applicant acts** (submits, pays, withdraws, appeals) | Same: domain change and message correlation in one transaction | Rolls back. If a deadline fired at the same moment, the user gets a 409 with an explanation. |
| **External side effects** (emails, notifications) | The service task is marked **async**: the job is saved in the same transaction, then runs separately in the background | Retried (3 times by default), then becomes an **incident** that admins can retry from our UI |
| **Two people act at once** | Optimistic locking in both the domain and the engine, unique keys in the database | The second one is repeated with fresh data (`@RetryOnConflict`). If that shows that a colleague was faster, they get a 409. Background jobs retry on their own. |

- **Emails can repeat only in one case:** if the app dies between sending and committing. The notification log prevents all other duplicates.
- **Uploaded files are not transactional.** They are stored first and linked in the transaction. After a rollback the new file is removed, and replaced files are only removed after the commit.

```mermaid
sequenceDiagram
  actor Clerk
  participant UI as Angular
  participant API as Task API
  participant H as VerifyDocuments handler
  participant E as Operaton (embedded)
  participant DB as PostgreSQL
  Clerk->>UI: Submit "incomplete, site plan missing"
  UI->>API: POST /api/tasks/{id}/completion (formKey pt:verify-documents)
  API->>DB: BEGIN
  API->>E: Load task, check assignee and step
  API->>H: Handle typed submission
  H->>DB: Save document check, append timeline entry
  H->>E: Complete task (documentsComplete = false)
  E->>DB: Save new process state and email job
  API->>DB: COMMIT
  API-->>UI: 204 No Content
  E-)DB: Later: background job sends the email
```

### 5.5 Task inbox and task actions

- **Inbox:** task query by assignee or candidate groups → business keys for that page → one domain query for the details. The number of queries doesn't depend on the number of rows.
- **Claim:** if someone else was faster, the API returns 409. Only the assignee can complete a task.
- **Typed actions:** `POST /api/tasks/{id}/completion` takes one payload type per `formKey`. A registry maps each `formKey` to its handler.
- **Consistency tests** read the BPMN files and fail the build when:
  - a `formKey` has no backend handler or no Angular form;
  - an expression refers to a bean that doesn't exist, or a delegate is never used;
  - a message, signal, error or escalation has no matching constant;
  - a deadline name is missing from the configuration.

### 5.6 Case status, milestones and timeline (ADR-008)

- Milestones are **intermediate none events** in the diagram, such as "Document check started". Each has an execution listener `${milestones.reached(execution, 'IN_DOCUMENT_CHECK')}` that updates the status and adds a timeline entry.
- The domain enforces valid status changes: `DRAFT → SUBMITTED → AWAITING_PAYMENT → IN_DOCUMENT_CHECK ⇄ AWAITING_DOCUMENTS → IN_REVIEW → AWAITING_INSPECTION ⇄ AWAITING_REMEDIATION → AWAITING_DECISION → APPROVED | REJECTED → IN_APPEAL → APPROVED | AWAITING_DECISION | REJECTED_FINAL`, plus `WITHDRAWN` and `CANCELLED_UNPAID`.

### 5.7 Deadlines (ADR-009)

Timers and due dates call the `sla` bean, for example `${sla.duration('payment')}`, which reads `papertrail.sla.*`. A changed value applies to timers created from then on.

| Name | Default | `demo` profile |
|---|---|---|
| `enquiryAnswer` | 3 days | 5 min |
| `identityCheck` | 2 days | 5 min |
| `documentCheck` | 2 days | 2 min |
| `documentResubmission` | 14 days | 10 min |
| `payment` | 7 days | 5 min |
| `scheduleWarning` / `scheduleDeadline` | 3 / 5 days | 2 / 4 min |
| `reassignment` | 1 day | 5 min |
| `inspectionReport` / `structuralReview` | 2 / 5 days | 5 min |
| `remediation` | 30 days | 10 min |
| `appealWindow` | 30 days | 10 min |
| `voting` | 10 days | 5 min |
| `departmentalReview` | 10 days | 5 min |
| `decision` / `signOff` | 5 / 2 days | 5 min |
| `appealAdmissibility` / `chairDecision` | 3 / 5 days | 5 min |
| `holderContact` | 5 days | 5 min |
| `caseSla` | 60 days | 15 min |
| `overdueReview` / `moratoriumAssessment` | 2 / 5 days | 5 min |

### 5.8 Security (ADR-011)

- Keycloak realm `paper-trail`. Roles control API access. Groups become candidate groups for tasks.
- The backend validates JWTs. Task access requires being the assignee, or a member of a candidate group in order to claim.
- Applicants only see their own applications and enquiries. Staff never see drafts, nor their documents.
- Business rules on people: the signer is not the decider, the appeal panel excludes earlier deciders, only the assigned inspector records findings.
- Uploads: size limit, allowed content types, random storage names.
- No password in the code. The backend has no default for the database, and the Compose setup reads its passwords from `.env`, with public defaults for this machine only.
- The SPA and API share one origin through nginx, so CORS isn't needed.
- **Keycloak in Docker:** the browser reaches Keycloak at `http://localhost:8180`, the backend at `http://keycloak:8080`. Keycloak gets a fixed public hostname, and the backend fetches keys internally while checking the public issuer. **[Check]**

### 5.9 Observability

- Health and metrics through Actuator, including the number of running processes and of stuck steps.
- The log repeats the timeline of every case and has one line per changing request, email, task and process message (ADR-017). It never contains tokens or personal details. [OPERATIONS.md](OPERATIONS.md) shows how to read it.
- JSON logs in containers. Every line of a request names the user. Lines from process steps carry the case ID, the process instance ID and the step.
- A step that is stuck raises an error in the log, once.
- The admin monitor shows instances, highlighted diagrams, incidents and a retry button, built on engine services (ADR-016).

### 5.10 Patterns used

Modular monolith · Hexagonal architecture · Anti-corruption layer around the engine · Strategy + Registry (task actions) · State machine (case status) · Saga with compensation (P5) · Transactional jobs for side effects · Contract-first API · Test data builders.

---

## 6. Frontend design

**Stack:** Angular 22 (standalone components, signals), Angular Material, typed reactive forms, OIDC client, generated API client, **bpmn-js** (viewer only), Vitest, Playwright, ESLint, Prettier.

```
frontend/src/app/
  core/          sign-in, role guards, http interceptors, layout, navigation by role
  shared/        status badge, deadline chip, timeline, file upload, bpmn-viewer
  api/           generated client (excluded from coverage)
  features/
    applicant/   applications, submission wizard, documents, simulated payment, withdraw, appeal, enquiries, profile
    inbox/       my tasks and my groups' tasks, claim, task page
    task-forms/  one lazy-loaded component per formKey
    cases/       staff case view: data, documents, reviews, inspection, decision, timeline, live diagram
    admin/       process monitor, incidents and retry, declare moratorium, run renewal scan
```

- **Task form registry:** maps each `formKey` to a component. The keys come from the API contract, so a missing form doesn't compile. A backend test compares the contract with the BPMN files.
- **Task forms (16):** `answer-enquiry`, `verify-identity`, `verify-documents`, `schedule-inspection`, `reassign-inspection`, `record-inspection`, `structural-review`, `departmental-review`, `decide-application`, `supervisor-signoff`, `review-overdue-case`, `assess-moratorium`, `appeal-admissibility`, `panel-vote`, `chair-decision`, `contact-holder`.
- **State:** signals and small feature services. No NgRx unless the app outgrows this. The inbox refreshes by polling.

---

## 7. API contract

`api/openapi.yaml` is written first and generates the Spring interfaces and the Angular client. Both are generated on every build and never committed. CI lints the contract.

| Area | Endpoints (indicative) |
|---|---|
| Me | `GET /api/me` |
| Enquiries | `POST /api/enquiries`, `GET /api/enquiries/mine` |
| Applicant | `GET` and `PUT /api/applicant-profile` (own profile only) |
| Applications | `POST /api/applications` (draft), `PUT /api/applications/{id}`, `GET /api/applications/mine`, `GET /api/applications/{id}` |
| Application actions | `POST /api/applications/{id}/` + `submit`, `documents`, `documents/resubmission`, `payment`, `withdrawal`, `remediation-completed`, `appeals` (also `GET`), `appeals/withdrawal` |
| Tasks (staff) | `GET /api/tasks`, `GET /api/tasks/{id}`, `POST` and `DELETE /api/tasks/{id}/claim`, `POST /api/tasks/{id}/completion` |
| Cases (staff) | `GET /api/cases`, `GET /api/cases/{id}` (with timeline and notes), `GET /api/cases/{id}/reviews`, `GET /api/cases/{id}/processes` (diagrams + highlights) |
| Admin | `GET /api/admin/processes`, `GET /api/admin/processes/{key}/instances`, `GET /api/admin/cases/{id}`, `GET /api/admin/incidents`, `POST /api/admin/incidents/{id}/retry`, `GET` and `POST /api/admin/moratoriums`, `GET` and `POST /api/admin/renewal-scans` |

---

## 8. Data model

One PostgreSQL database. Flyway manages both our tables and the engine's `ACT_*` tables (using Operaton's official SQL scripts), so every schema change is versioned. The engine's automatic schema updates stay off. Our code never reads or writes `ACT_*` tables directly.

| Table | Key columns |
|---|---|
| `applicant`, `applicant_finding` | id, reference (`AP-2026-000001`), username, account_name, email, details (name, date of birth, address, document), attempt, status, rejection_reason, checked_by; one row per finding of the pre-check |
| `enquiry` | id, reference (`EN-2026-000001`), applicant (username, name, email), subject, question, status, answer, answered_by |
| `permit_application` | id, reference (`PT-2026-000123`), applicant_id, permit_type, site_address, region, estimated_cost, heritage_zone, flood_zone, status, risk_level, fee, approved, decision_reason, decided_by, signed_by, permit_number, permit_issued_on, permit_expires_on, appeal_until, version |
| `document` | id, application_id, type, round, filename, size, storage_key, uploaded_at |
| `document_check`, `document_check_problem` | application_id, round, note, checked_by, checked_at; one row per document to send again |
| `departmental_review` | id, application_id, department, recommendation, comments, reviewer |
| `visit` | id, application_id, number, inspector, visit_at, outcome, report, structural_concern, safety_hazard, engineer, assessment |
| `payment` | id, application_id, amount, receipt, paid_at, booked_at, refunded_at |
| `appeal`, `appeal_panel`, `appeal_vote` | grounds, checked_by, inadmissible_because, chair, chair_reason, outcome; member; member, vote, reason, cast_at |
| `renewal_scan`, `renewal_reminder` | started_by, found, emailed, reached, not_reached, finished_at; application_id, scan_id, status |
| `moratorium`, `case_note` | reason, declared_by; application_id, kind, text, author |
| `case_event` | id, case_id, type, actor, occurred_at, internal |
| `notification` | dedupe_key, recipient, subject, sent_at |

---

## 9. BPMN/DMN modeling conventions

Written up in `processes/README.md` and enforced where possible by **bpmnlint** in CI:

- **Tool:** Camunda Modeler, with diagrams created for **Camunda 7**. Not Camunda 8, whose files Operaton can't run.
- **Lint rules:** the standard rules, the `camunda-platform-7-24` compatibility rules, and our own rule against generated IDs like `Activity_0x1y2z3`.
- **IDs and labels:** meaningful, stable IDs (`Task_VerifyDocuments`). Tasks are verb + object, gateways are questions, end events are outcomes.
- **History time to live** is set on every process and decision. Operaton refuses to deploy models without it.
- Explicit gateways only, with a default flow on every exclusive and inclusive split.
- **Expressions** in BPMN are JUEL and call only a few named beans. Decision tables use FEEL. No scripts in models.
- **Async markers** go on every service task with an external side effect, and before parallel joins.
- Messages and signals in PascalCase, error and escalation codes in SCREAMING_SNAKE_CASE, all mirrored as constants.
- Lanes are documentation only.

---

## 10. Testing strategy and coverage gates

### 10.1 Test layers

| Layer | Tooling | What it covers |
|---|---|---|
| Domain and use cases | JUnit, AssertJ, Mockito | Business rules, status changes, handlers, delegates |
| Web | `@WebMvcTest`, mock JWTs | Validation, error format, authorization |
| Persistence | Testcontainers PostgreSQL | Repositories, migrations, constraints |
| Architecture | Spring Modulith, ArchUnit | Module boundaries, engine isolation |
| Model consistency | JUnit reading the BPMN files | The checks listed in [§5.5](#55-task-inbox-and-task-actions) |
| **Process tests** | Operaton's JUnit extension, Operaton Assert, **BPMN coverage extension**, in-memory H2 | **Every path of every BPMN**: timers, messages, errors, escalation, compensation, multi-instance |
| **Decision tests** | DMN engine, parameterized tests | Every rule of every decision table |
| Integration | `@SpringBootTest`, Testcontainers PostgreSQL | API → domain → engine → database, including rollback, retries and incidents |
| Frontend | Vitest, Angular TestBed, Material harnesses | Components, forms, guards, form registry |
| End to end | **Playwright** on the `e2e` compose profile | One journey per process, one across all of them, accessibility checks |

**How process tests work:** no Spring and no Docker, so they run in seconds. Delegates are mocks. Child processes are replaced by tiny stubs. Timers are tested by moving the engine clock and running the due job.

### 10.2 Coverage gates (CI fails below these)

| Gate | Tool | Threshold | Excluded |
|---|---|---|---|
| Backend lines and branches | JaCoCo, all test types combined | **≥ 95% each** | Generated API code |
| **Every BPMN process** (steps and paths) | `operaton-process-test-coverage` | **≥ 95% each** (target 100%) | Nothing |
| **Every decision table** (rules) | Our own small test listener | **≥ 95% each** (target 100%) | Nothing |
| Frontend statements, branches, functions, lines | Vitest | **≥ 95% each** | Generated API client, `main.ts` |

- The BPMN library checks coverage **per test class**, so each process has exactly one process test class. That makes the class threshold a per-process threshold. It also writes an HTML report with the covered paths drawn on the diagram.
- It **doesn't cover DMN**, so we record which rules matched with a listener of our own and compare them with the rules in the file.
- **Mutation testing** (PIT, nightly) on the domain classes shows whether the tests would actually catch a bug. The run fails below 95%.

---

## 11. Repository layout, Docker Compose, local dev, CI

### 11.1 Layout

```
paper-trail/
├─ compose.yaml          whole stack, profiles: infra | demo | e2e
├─ compose.e2e.yaml      turns it into a test system with a database of its own
├─ processes/            BPMN and DMN files, lint rules, modeling conventions
│  ├─ bpmn/              p1-enquiry.bpmn … p7-permit-renewal-reminders.bpmn
│  └─ dmn/               application-classification, inspector-assignment, appeal-outcome
├─ api/openapi.yaml      API contract
├─ backend/              Spring Boot, Maven wrapper, Dockerfile (includes processes/ as resources)
├─ frontend/             Angular, Dockerfile, nginx.conf
├─ e2e/                  Playwright, Dockerfile
├─ infra/keycloak/       realm import: roles, groups, clients, demo users
├─ docs/                 PLAN.md, DEMO.md, OPERATIONS.md, adr/
├─ CHANGELOG.md          what each version brought
└─ .github/workflows/    ci.yml, nightly.yml
```

### 11.2 Docker Compose

| Service | Image | Profiles | Notes |
|---|---|---|---|
| `postgres` | `postgres:16` | infra, demo, e2e | Domain and engine tables, named volume |
| `keycloak` | Keycloak 26 | infra, demo, e2e | Imports the realm on start |
| `mailpit` | Mailpit | infra, demo, e2e | Shows every email the system sends |
| `backend` | `backend/Dockerfile` | demo, e2e | Includes the engine. Short deadlines and seeded data in `demo`. |
| `frontend` | `frontend/Dockerfile` | demo, e2e | nginx serves the SPA and forwards `/api` |
| `e2e` | `e2e/Dockerfile` | e2e | Runs Playwright, and its exit code decides the result |

Development (infrastructure only, app started from the IDE):

```powershell
docker compose --profile infra up -d
```

Full demo:

```powershell
docker compose --profile demo up -d --build
```

End-to-end tests:

```powershell
docker compose -f compose.yaml -f compose.e2e.yaml --profile e2e up --build --abort-on-container-exit --exit-code-from e2e
```

- **Images:** multi-stage builds, non-root users, health checks, and services that wait for their dependencies.
- **Demo data:** applications in different stages, so every persona has work waiting. Seeding goes through the normal use cases, so the data is always valid.
- **Skipping waiting times in end-to-end tests:** `compose.e2e.yaml` switches on the `e2e` Spring profile, which lets a test fire one timer of one case. A test verifies that the endpoint is refused without that profile, and nginx never forwards it.

### 11.3 This machine

| Tool | Found | Needed |
|---|---|---|
| JDK | 25.0.4 and 26.0.1 | **25.** The Maven wrapper already uses it. Plain `java` on the PATH is 26, which Operaton isn't tested on. |
| Maven | not installed | Not needed, the project ships the Maven wrapper |
| Node | 26.15 | Fine. Angular 22 supports it. Docker and CI use 24 LTS. |
| Docker | 29.9 (Rancher Desktop), Compose 5.7 | Fine. Testcontainers needs the *dockerd (moby)* engine, which is the one running. |

### 11.4 CI (GitHub Actions)

1. **processes:** lint all models.
2. **contract:** lint the API spec.
3. **backend:** all backend tests and gates. Publishes the JaCoCo and BPMN coverage reports.
4. **frontend:** lint, tests with coverage, production build.
5. **e2e:** Playwright on the compose stack, with traces kept on failure.
6. **nightly:** mutation testing of the business rules (at least 95% of the changes must be noticed), and an audit of the Java and npm dependencies.

---

## 12. Delivery plan (phases)

**Every phase is done when:** models are linted, the coverage gates pass, the end-to-end journey for the new process passes, decisions are documented, and the feature works in the `demo` profile.

| Phase | Scope | Size |
|---|---|---|
| **0: Foundations** (done) | Project scaffolding, compose profiles, Keycloak realm, CI with all gates, and the [Phase 0 checks](#13-phase-0-checks) | M |
| **1: P1 end to end** (done) | Sign-in, engine integration, inbox, task actions, first form, async email, timeline, error handling. Every later phase reuses this. | L |
| **2: P2 Applicant verification** (done) | Profile, pre-check, identity form | S |
| **3: P3 Document check** (done) | Upload and storage, screening, resubmission, reminders. Uses a temporary mini P5 that only calls P3. | M |
| **4: P4 Inspector visit** (done) | First decision table, scheduling, escalation, remediation loop | M |
| **5: P5 Permit application** (done) | Full orchestrator, classification, simulated payment and refund, reviews, decision and sign-off, side tasks. Case view with the live diagram. | L |
| **6: P6 Appeal** (done) | Admissibility, panel, voting, chair, appeal withdrawal. Connected to P5. | M |
| **7: P7 Renewal reminders** (done) | Timer and manual start, reminders, clerks contact holders whose address is gone | S |
| **8: Monitor and polish** (done) | Admin monitor, incidents, moratorium screen, metrics and JSON logs, cross-process journey, accessibility on phones and in the dark, [demo script](DEMO.md), README | M |

P3 and P4 come before P5 because P5 calls them.

---

## 13. Phase 0 checks

All seven passed on 2026-12-24. Checks 1 to 6 stay in the build as tests under `backend/src/test/java/io/papertrail/checks`, check 7 as the sign-in journey in `e2e/`.

| # | Question | Result |
|---|---|---|
| 1 | Do JPA and the engine share one transaction? | **Yes.** A late failure or a failing delegate rolls back both sides. Failed jobs become incidents and can be retried. |
| 2 | Do `camunda:` files run on 2.2.3, and can our tests read them? | **Yes**, for files written with the Modeler's own libraries, and since 2026-12-30 also for files saved in the Modeler app itself ([ADR-014](adr/014-camunda-modeler.md)). |
| 3 | Does the BPMN coverage library work with these versions? | **Yes, with a workaround.** Its hook crashes on any compensation event. A small adapter in our test engine fixes that. |
| 4 | Can we measure DMN rule coverage? | **Yes**, with a small listener of our own. |
| 5 | Does withdrawal in P5 refund exactly once? | **Yes.** Withdrawing during the assessment refunds once and cancels the child process. Before payment, nothing is refunded. |
| 6 | Do list variables work as JSON? | **Yes.** An empty list skips the multi-instance task. |
| 7 | Does Keycloak sign-in work from the browser and inside Docker? | **Yes**, on the host and in the `e2e` containers. |

Also proven along the way: errors and escalations cross call activities, terminate ends close open side tasks, and every coverage gate fails when coverage is too low.

---

## 14. Risks and mitigations

| Risk | Mitigation |
|---|---|
| Operaton is a community project without a vendor behind it | The engine is isolated in one module. Releases are frequent (2.2.3 shipped 2026-12-18). |
| The BPMN coverage library has one published release (May 2026) and one listed developer | Test-only dependency. It already needed one workaround (ADR-012). If it breaks, we record coverage from engine history ourselves. |
| Camunda Modeler may drop Camunda 7 diagrams some day | Models are plain BPMN files. Operaton Modeler 1.0 is in preparation. |
| Operaton and Spring Boot versions drift apart | Upgrade them together, using Operaton's compatibility table |
| Slow work inside a user's transaction | Side effects are async. A consistency test requires the async marker on those tasks. |
| Process tests run on H2, production on PostgreSQL | Integration tests run the same processes on PostgreSQL |
| Engine history grows without limit | History time to live on every model, plus the engine's cleanup job |
| 95% branch coverage invites shallow tests | Mutation testing, and only generated code is excluded |
| The UI grows too large (16 forms, 10 personas) | Shared form scaffold, standard Material components, fixed scope per phase |

---

## 15. Defaults to confirm

The engine question is settled. For the rest, I'll use these defaults unless you say otherwise:

| Topic | Default |
|---|---|
| Domain | Fictional municipal permit office |
| Number of processes | 7. To get to 5, drop P2 and P7. |
| Meaning of "95%" | Lines **and** branches in backend and frontend, plus every BPMN process and decision table on its own |
| Sign-in | Keycloak |
| UI language | English only |
| CI | GitHub Actions |
| Hosting | Local Docker only |

---

## 16. Appendices

### 16.1 Version baseline (as of 2026-12-24)

| Component | Version | Source |
|---|---|---|
| Operaton | 2.2.3 | Latest stable. 2.3.0 is at its first milestone. |
| Spring Boot | **4.1.4** | The version Operaton pairs with 2.2.3. Not 4.2, which isn't in its compatibility table. |
| Java | 25 | Supported by Operaton |
| PostgreSQL | 16 | Newest on Operaton's supported list |
| Spring Modulith | 2.1.3 | The line for Spring Boot 4.1 |
| Angular / Vitest / bpmn-js | 22.x / 5.x / 18.x | npm |
| bpmnlint / camunda-compat plugin | 12.x / 2.63.x | npm |
| `operaton-process-test-coverage` | 1.0.0 (`io.github.ronalders`) | Maven Central |
| Keycloak / Node | 26.8.4 / 24 LTS | Container images |

References: [Operaton releases](https://github.com/operaton/operaton/releases) · [Spring Boot compatibility](https://docs.operaton.org/docs/documentation/user-guide/spring-boot-integration/version-compatibility/) · [Supported environments](https://docs.operaton.org/docs/documentation/introduction/supported-environments/) · [Migrating from Camunda 7 (namespaces)](https://docs.operaton.org/docs/documentation/update/camunda-to-operaton) · [Compensation](https://docs.operaton.org/docs/documentation/reference/bpmn20/events/cancel-and-compensation-events) · [Escalation](https://docs.operaton.org/docs/documentation/reference/bpmn20/events/escalation-events) · [DMN hit policies](https://docs.operaton.org/docs/documentation/reference/dmn/decision-table/hit-policy) · [Testing](https://docs.operaton.org/docs/documentation/user-guide/testing) · [Coverage library](https://github.com/ronalders/operaton-process-test-coverage)

### 16.2 ADR backlog

001 Engine and licensing · 002 Modular monolith · 003 Backend as the only entry point · 004 Data ownership and minimal variables · 005 Transactions and async jobs · 006 Task inbox · 007 Typed task actions · 008 Milestones · 009 Deadlines from configuration · 010 Spec-first API · 011 Identity and authorization · 012 Testing and coverage gates · 013 Docker Compose and images · 014 Camunda Modeler and namespaces · 015 Live diagram for staff · 016 Monitoring in our own UI · 017 Logs

### 16.3 Demo users (fictional, created by the Keycloak realm import)

| User | Persona |
|---|---|
| `alice`, `bob` | Applicant |
| `carol` | Clerk |
| `ivan` / `irene` | Inspector (north / south) |
| `erin` | Structural engineer |
| `fiona` / `ethan` / `hannah` | Department reviewer (fire / environment / heritage) |
| `oscar` | Case officer |
| `sam` | Supervisor |
| `paula`, `peter`, `petra`, `quinn` | Appeals board |
| `charles` | Appeals chair |
| `adam` | Admin |
