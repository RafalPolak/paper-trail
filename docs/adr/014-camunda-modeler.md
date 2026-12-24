# ADR-014: Camunda Modeler in Camunda 7 mode

**Status:** accepted, 2026-12-24

**Context.** Operaton is getting its own modeler, but it has no release yet.

**Decision.** Draw models in Camunda Modeler for Camunda 7 and keep the `camunda:` namespace.

**Evidence.** The check models were written with the libraries Camunda Modeler uses to save files. Operaton 2.2.3 deploys and runs them, and its model API reads their `camunda:` attributes.

**Consequences.** Should the Modeler drop Camunda 7 one day, the files are standard BPMN and can move to Operaton Modeler.
