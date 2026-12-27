package io.papertrail.inspection.domain;

/** What a visit showed. The process decides with it whether an inspector has to come again. */
public enum Outcome {
    PASS,
    /** Something is wrong, but the applicant can repair it. */
    REMEDIABLE,
    FAIL
}
