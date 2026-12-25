# ADR-011: Keycloak for sign-in, authorization in our API

**Status:** accepted, 2026-12-24

**Decision.** Keycloak signs users in (authorization code flow with PKCE). The backend validates the token and decides what a user may do. Realm roles control API access. Keycloak groups become candidate groups for tasks. The engine's own authorization stays off.

**Consequences.**
- People are identified by their username, in our data and in the engine. It is readable in the history, and Keycloak doesn't allow changing it.
- Tokens carry the address the browser uses for Keycloak. Containers can't reach that address, so the backend takes the issuer and the key URL as two separate settings.
- Everything outside `/api` and the health check is refused, so an engine endpoint added by accident would not be reachable.
- A role that should read whole case files has to be in `CurrentUser.isCaseStaff()`. Everybody else gets "forbidden", or "not found" for a single document.
- The members of the appeals board are listed in `papertrail.appeals.board`, because the backend can't search Keycloak. `AppealBoardTest` fails when that list and the demo realm differ.
- Votes on an appeal stay secret until it is decided. Applicants read the reasons of the majority, but not who wrote them.
