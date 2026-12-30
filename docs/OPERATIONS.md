# Operations

How to configure the backend, how to follow a case through the log, and what to change before anybody else can reach the system. For the everyday view, sign in as an administrator and open *Processes*.

## Settings

The backend reads these environment variables. `compose.yaml` sets them for the demo.

| Variable | Default | Meaning |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5433/papertrail` | Database for our tables and those of the engine |
| `DB_USERNAME`, `DB_PASSWORD` | **none** | Without them the backend can't sign in to the database, so it doesn't start. Only the `dev` profile has a default. |
| `OIDC_ISSUER_URI` | Keycloak on this machine | Address of the realm, as the browser sees it |
| `OIDC_JWK_SET_URI` | Keycloak on this machine | Where the backend downloads the keys that sign tokens |
| `SMTP_HOST`, `SMTP_PORT` | `localhost`, `1026` | Mail server |
| `DOCUMENTS_DIRECTORY` | `data/documents` | Where uploaded files are kept. Back it up together with the database. |
| `SERVER_PORT` | `8091` | Port of the API |
| `SPRING_PROFILES_ACTIVE` | none | See below |
| `LOGGING_STRUCTURED_FORMAT_CONSOLE` | plain text | `ecs` writes one JSON object per line |
| `LOGGING_LEVEL_IO_PAPERTRAIL` | `INFO` | `DEBUG` also shows requests that only read |

| Profile | For | What it does |
|---|---|---|
| `dev` | Development. `spring-boot:run` switches it on. | Knows the public password of the local database |
| `demo` | The demo | Deadlines of minutes instead of weeks, and demo data |
| `e2e` | End-to-end tests | Lets **everybody** fire timers. The backend warns about it when it starts. Never use it anywhere else. |

Deadlines, the validity of permits and the members of the appeals board are under `papertrail` in [`application.yaml`](../backend/src/main/resources/application.yaml).

Ports and passwords of the Compose setup are in `.env`. Copy [`.env.example`](../.env.example) to get started.

## Which version is running

The backend names its version in the first lines of its log. JSON logs repeat it in every line, as `service.version`. The [changelog](../CHANGELOG.md) says what each version brought.

```powershell
docker compose --profile demo logs backend --no-log-prefix | Select-String "Starting PaperTrailApplication"
```

## Follow a case

Every case has an ID. It is the last part of the address of its page. Search the log for it:

```powershell
docker compose --profile demo logs backend --no-log-prefix | Select-String "<ID of the case>"
```

You see who did what, which process steps ran, and which emails went out. In JSON logs these fields help:

| Field | Contains |
|---|---|
| `user` | Who is signed in. Missing in background steps. |
| `businessKey` | The case a process step works on |
| `processInstanceId`, `activityId` | The process and its step, set by the engine |

[ADR-017](adr/017-logs-tell-the-story-of-a-case.md) explains the levels, and what is never logged.

## When something is wrong

| You see | It means | What to do |
|---|---|---|
| `ERROR` "Step … is stuck" | A background step failed too often. The case waits. | Read the engine's log line about the same step, fix the cause, then open *Processes* and click *Run again*. |
| `ERROR` "… failed after … ms" | A request ended with an unexpected error. Nothing was changed. | The stack trace is in the next lines. |
| `WARN` "was refused with 401" | A missing or invalid token. The line says why. | Normal after a long break. Many of them can mean that the clocks differ or that `OIDC_ISSUER_URI` is wrong. |
| `WARN` "was refused with 403" | Somebody tried something their role doesn't allow | The UI doesn't offer such things, so look at who it was. |
| `WARN` "Couldn't remove the file" | A replaced document is still on the disk | Delete the file by hand. |
| Many `INFO` "lost a race" | People and background steps change the same cases at the same time | Harmless, because the action is repeated. If it happens all the time, look for a slow step. |

For a monitoring system, `/actuator/metrics` offers `papertrail.steps.stuck` and `papertrail.processes.running` to administrators. An alert on the first one is the most useful. `/actuator/health` needs no sign-in.

## Before you put it on a network

The Compose setup is made for one machine. Every port is bound to `127.0.0.1`, and all default passwords are public. Real use needs at least:

- [ ] Your own passwords for the database and Keycloak, kept outside of the repository.
- [ ] A realm without the demo users, and with `sslRequired`, protection against guessed passwords, and rules for good ones.
- [ ] Keycloak in production mode (`start` instead of `start-dev`) with a database of its own.
- [ ] HTTPS in front of nginx and Keycloak. Tokens travel with every request.
- [ ] No `demo` or `e2e` profile.
- [ ] A mail server that asks for a user and a password (`SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD`).
- [ ] A virus scanner for uploads. We only check that a file really is a PDF, JPEG or PNG.
- [ ] Limits for how much one user can upload and how often they can call the API.
- [ ] Backups of the database and the documents, taken together.
