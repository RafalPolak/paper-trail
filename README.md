# Paper Trail

A fictional permit office that runs on BPMN processes. Applicants and staff only ever see our own UI. The process engine, [Operaton](https://operaton.org), is embedded in the backend and never exposed.

**Version 1.0.0.** All seven processes run end to end. See [what's in it](CHANGELOG.md), the [plan](docs/PLAN.md) and the [decision records](docs/adr/README.md).

| Folder | What's in it |
|---|---|
| [`processes/`](processes/README.md) | BPMN and DMN models. Open them with Camunda Modeler 5.40 or newer. |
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

Open <http://localhost:8090> and sign in as any demo user. The password is always `demo`, unless you [set another one](docs/OPERATIONS.md#settings).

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

To show it to somebody, follow the [demo script](docs/DEMO.md): six of the seven processes in 15 minutes. Or try single processes:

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
1. Sign in as `carol`, claim the task about *12 Mill Lane* and ask for the missing documents. Alice has paid the fee, but forgot all documents.
2. Sign in as `alice`, open the application, upload two files (PDF, JPEG or PNG) and send them.
3. Back as `carol`, open the files and accept them, or ask again. After two more tries the application is rejected, and also if Alice sends nothing for ten minutes.

**Try an inspector visit:**
1. Finish the document check above. The site is north of the river, so the task goes to `ivan`.
2. Sign in as `ivan`, claim *Schedule visit* and choose a time a minute or two from now. If nobody does this within four minutes, `sam` has to find another team.
3. When it is time, the visit appears under *My tasks*. Write down what you found and ask for a repair.
4. As `alice`, report that the repairs are done. An inspector then comes again.

**Try a decision:**
1. The site is in the flood zone, so the environment department has a say, too. Sign in as `ethan` and write a review.
2. Sign in as `oscar`, open *Cases* and then Alice's case. The diagram shows what is done and what is still missing.
3. Once the inspection and the review are done, claim *Decide application* and approve it.
4. As `alice`, find the number of the permit on the application page and in the email.

**Try an appeal:**
1. Apply as `alice` for a renovation below 250,000 euros outside the special zones, upload both documents and pay. `carol` accepts the documents, `oscar` rejects the application.
2. As `alice`, open the application and appeal. You have ten minutes.
3. As `carol`, claim *Check admissibility* and let a panel vote.
4. Three of `paula`, `peter`, `petra` and `quinn` now have the vote under *My tasks*. As soon as two agree, the third vote disappears. After five minutes, `charles` decides alone.

**Try renewal reminders:**
1. Sign in as `adam`, open *Renewals* and click *Search now*. Two old permits expire soon.
2. Alice gets an email. Bob's old address doesn't work any more, so `carol` finds the task *Contact permit holder*.
3. When Carol has saved the result, Adam sees who heard about it, and how.

**Try the monitor:**
1. Sign in as `adam`. *Processes* shows what is running. From there you get to every case and its diagrams.
2. Open *Moratoriums* and declare one. Every open application gets a task for `sam`, whose answer ends up in the case file.
3. The last act of the [demo script](docs/DEMO.md#act-6-when-something-really-breaks-4-minutes) shows how a step gets stuck, and how to run it again.

For more, apply as `alice` yourself: a project above 250,000 euros also needs the signature of `sam`. Withdraw an application before the decision, and the fee comes back. The payment is simulated, no real money moves.

Emails the system sends show up at <http://localhost:8026>. That server only knows addresses that end with `@paper-trail.example` and refuses all others. To change ports or passwords, copy `.env.example` to `.env`.

Stop the demo and delete its data:

```powershell
docker compose --profile demo down -v
```

**If a build fails with a certificate error** (`PKIX path building failed`, `UNABLE_TO_VERIFY_LEAF_SIGNATURE`): an antivirus program or company proxy replaces HTTPS certificates with its own, and containers don't know that one. Add an exception for `repo.maven.apache.org` and `registry.npmjs.org` there.

**To see what happens behind the scenes**, search the log of the backend for the ID of a case. [Operations](docs/OPERATIONS.md) explains how, and lists all settings.

The default passwords are public. Never put this setup on a network. If you want to, start with [this list](docs/OPERATIONS.md#before-you-put-it-on-a-network).

## Develop

You need JDK 25 and Node 24 or newer. Maven comes with the project. Start the database, Keycloak and the mail catcher:

```powershell
docker compose --profile infra up -d
```

Start the backend on port 8091:

```powershell
cd backend; .\mvnw.cmd spring-boot:run
```

That switches on the `dev` profile, which knows the password of the local database. In an IDE, set `SPRING_PROFILES_ACTIVE=dev` yourself.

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

## Release a new version

1. Set the same version in `backend/pom.xml`, `api/openapi.yaml` and the frontend (`cd frontend; npm version <version> --no-git-tag-version`).
2. Describe the changes in the [changelog](CHANGELOG.md), and update the version at the top of this page.
3. Commit on `main` and tag that commit: `git tag -a v<version> -m "Paper Trail <version>"`.
4. Push `main` and wait until CI has passed. Then push the tag: `git push origin v<version>`. If CI fails, fix it and tag again. A tag that others can see never moves.
