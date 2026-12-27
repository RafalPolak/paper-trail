# ADR-013: One Compose file with three profiles

**Status:** accepted, 2026-12-24

**Decision.** `compose.yaml` holds everything. `infra` starts what developers need, `demo` the full system, `e2e` the full system plus Playwright. `compose.e2e.yaml` adds what only tests may have, and gives them containers and a database of their own.

**Consequences.**
- All ports are bound to this machine only. Ports and passwords can be changed in `.env`. The defaults avoid common ports, such as 5432 and 8080.
- The end-to-end browser runs in a container but uses the same public addresses as a real user. Chromium is told to send them to the containers.
- nginx serves the UI and forwards `/api`, so both share one origin and CORS isn't needed. A strict content security policy is on.
