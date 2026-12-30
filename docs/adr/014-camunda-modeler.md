# ADR-014: Camunda Modeler in Camunda 7 mode

**Status:** accepted, 2026-12-24

**Context.** Operaton is getting its own modeler, but it has no release yet.

**Decision.** Draw models in Camunda Modeler for Camunda 7 and keep the `camunda:` namespace.

**Evidence.** The check models were written with the libraries Camunda Modeler uses to save files. Operaton 2.2.3 deploys and runs them, and its model API reads their `camunda:` attributes.

On 2026-12-30, `pt-permit-application`, `pt-appeal` and `application-classification.dmn` were opened and saved in Camunda Modeler 5.55.0. Every element, attribute and expression survived. Only the layout and the version number changed, and the app left out `hitPolicy="UNIQUE"`, which is the default anyway. The saved files pass our lint rules and all backend tests. To repeat this with a copy of the `processes` folder, add `-Dprocesses.directory=<path>` to the Maven command.

**Consequences.** The files name Camunda 7.24 as their platform, so everybody needs Modeler 5.40 or newer. Older ones refuse to open them ([details](../../processes/README.md#before-you-draw)). Should the Modeler drop Camunda 7 one day, the files are standard BPMN and can move to Operaton Modeler.
