package io.papertrail.appeal.domain;

/** How an appeal ends. The main process continues with it. */
public enum Outcome {
    /** The project is approved after all. */
    UPHELD,
    DISMISSED,
    /** A case officer decides again. */
    REMANDED,
    INADMISSIBLE,
    WITHDRAWN
}
