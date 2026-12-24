# Paper Trail

A fictional permit office that runs on BPMN processes. Applicants and staff only ever see our own UI. The process engine, [Operaton](https://operaton.org), is embedded in the backend and never exposed.

**Status:** Phase 0 is done: the foundations, with sign-in working end to end. The first process arrives in Phase 1. See the [plan](docs/PLAN.md) and the [decision records](docs/adr/README.md).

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

Emails the system sends show up at <http://localhost:8026>. To change ports, copy `.env.example` to `.env`.

Stop the demo and delete its data:

```powershell
docker compose --profile demo down -v
```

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
| Models | `cd processes; npm install; npm run lint` |
| Whole system | `docker compose --profile e2e up --build --abort-on-container-exit --exit-code-from e2e` |

The build fails below 95% coverage of lines and branches, of every BPMN process, and of every decision table. Reports: `backend/target/site/jacoco`, `backend/target/process-test-coverage` and `frontend/coverage`.
