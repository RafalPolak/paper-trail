# ADR-010: Contract-first API, generated on every build

**Status:** accepted, 2026-12-24

**Decision.** `api/openapi.yaml` is written by hand. Every build generates the Spring interfaces and the Angular client from it. Generated code is never committed.

**Consequences.** Backend and frontend can't drift apart, because a contract change breaks compilation on both sides. Generated code is the only code left out of the coverage gates.
