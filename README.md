# Paper Trail

A fictional permit office that runs on BPMN processes. Applicants and staff only ever see our own UI. The process engine, [Operaton](https://operaton.org), is embedded in the backend and never exposed.

**Status:** four of seven processes run end to end: *General enquiry*, *Applicant verification*, *Document check* and *Inspector visit*. The main process, *Permit application*, connects the last two so far. See the [plan](docs/PLAN.md) and the [decision records](docs/adr/README.md).

| Folder | What's in it |
|---|---|
| [`processes/`](processes/README.md) | BPMN and DMN models, drawn in Camunda Modeler |
| `api/` | The API contract. Backend interfaces and the frontend client are generated from it. |
| `backend/` | Java 25, Spring Boot, embedded Operaton |
| `frontend/` | Angular |
| `e2e/` | Playwright tests that run against the whole stack |
| `infra/` | Keycloak realm with roles, groups and demo users |

## Run the demo

You only need Docker.

```powershell
docker compose --profile demo up -d --build
```

Open <http://localhost:8090> and sign in as any demo user. The password is always `demo`.

| User | Persona |
|---|---|
| `alice`, `bob` | Applicant |
| `carol` | Clerk |
| `ivan`, `irene` | Inspector (north, south) |
| `erin` | Structural engineer |
| `fiona`, `ethan`, `hannah` | Department reviewer (fire, environment, heritage) |
| `oscar` | Case officer |
| `sam` | Supervisor |
| `paula`, `peter`, `petra`, `quinn` | Appeals board |
| `charles` | Appeals chair |
| `adam` | Administrator |

**Try a general enquiry:**
1. Sign in as `alice` and ask a question.
2. Sign in as `carol` in a private window. Open *Group tasks*, claim the task and answer it. You have five minutes before it is overdue.
3. Find the email at <http://localhost:8026>, and the answer with its history on Alice's page.

**Try an applicant verification:**
1. Sign in as `carol`, claim the task about *Robert Applicant* and send his details back with a reason. He is `bob`, but registered under another name.
2. Sign in as `bob` and open *My profile*. You see the reason and can correct the details.
3. Back as `carol`, confirm the second attempt.

`alice` has nothing to do here. Her details raised no doubts, so she was verified without a clerk.

**Try a document check:**
1. Sign in as `carol`, claim the task about *12 Mill Lane* and ask for the missing documents. Alice forgot them all.
2. Sign in as `alice`, open the application, upload two files (PDF, JPEG or PNG) and send them.
3. Back as `carol`, open the files and accept them, or ask again. After two more tries the application is rejected, and also if Alice sends nothing for ten minutes.

**Try an inspector visit:**
1. Finish the document check above. The site is north of the river, so the task goes to `ivan`.
2. Sign in as `ivan`, claim *Schedule visit* and choose a time a minute or two from now. If nobody does this within four minutes, `sam` has to find another team.
3. When it is time, the visit appears under *My tasks*. Write down what you found and ask for a repair.
4. As `alice`, report that the repairs are done. An inspector then comes again.

Emails the system sends show up at <http://localhost:8026>. To change ports, copy `.env.example` to `.env`.

Stop the demo and delete its data:

```powershell
docker compose --profile demo down -v
```

**If a build fails with a certificate error** (`PKIX path building failed`, `UNABLE_TO_VERIFY_LEAF_SIGNATURE`): an antivirus program or company proxy replaces HTTPS certificates with its own, and containers don't know that one. Add an exception for `repo.maven.apache.org` and `registry.npmjs.org` there.

These passwords are public. Never put this setup on a network.

## Develop

You need JDK 25 and Node 24 or newer. Maven comes with the project. Start the database, Keycloak and the mail catcher:

```powershell
docker compose --profile infra up -d
```

Start the backend on port 8091:

```powershell
cd backend; .\mvnw.cmd spring-boot:run
```

Start the frontend at <http://localhost:4300>:

```powershell
cd frontend; npm install; npm start
```

## Test

| What | Command |
|---|---|
| Backend, processes and decision tables | `cd backend; .\mvnw.cmd verify` (needs Docker) |
| Frontend | `cd frontend; npm test` |
| Mutation tests, also run every night | `cd backend; .\mvnw.cmd -Pmutation test-compile org.pitest:pitest-maven:mutationCoverage` |
| Models | `cd processes; npm install; npm run lint` |
| Whole system | `docker compose -f compose.yaml -f compose.e2e.yaml --profile e2e up --build --abort-on-container-exit --exit-code-from e2e` (stop the demo first, both use the same ports) |

The build fails below 95% coverage of lines and branches, of every BPMN process, and of every decision table. Reports: `backend/target/site/jacoco`, `backend/target/process-test-coverage` and `frontend/coverage`.
