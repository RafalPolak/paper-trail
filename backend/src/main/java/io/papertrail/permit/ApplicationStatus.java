package io.papertrail.permit;

/** Where an application stands. Everything after {@code SUBMITTED} is a milestone of its process. */
public enum ApplicationStatus {
    DRAFT,
    SUBMITTED,
    IN_DOCUMENT_CHECK,
    AWAITING_DOCUMENTS,
    IN_REVIEW,
    AWAITING_INSPECTION,
    AWAITING_REMEDIATION,
    AWAITING_DECISION,
    REJECTED_INCOMPLETE
}
