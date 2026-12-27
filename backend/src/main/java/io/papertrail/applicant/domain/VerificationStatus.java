package io.papertrail.applicant.domain;

/** How far we are with checking who an applicant is. */
public enum VerificationStatus {
    IN_VERIFICATION,
    VERIFIED,
    REJECTED
}
