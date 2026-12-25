package io.papertrail.inspection.domain;

public enum Outcome {
    PASS,
    /** Something is wrong, but the applicant can repair it. */
    REMEDIABLE,
    FAIL
}
