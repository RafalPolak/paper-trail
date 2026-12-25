package io.papertrail.permit;

/** Where an application stands. Everything after {@code SUBMITTED} is a milestone of its process. */
public enum ApplicationStatus {
    DRAFT,
    SUBMITTED,
    AWAITING_PAYMENT,
    CANCELLED_UNPAID,
    IN_DOCUMENT_CHECK,
    AWAITING_DOCUMENTS,
    IN_REVIEW,
    AWAITING_INSPECTION,
    AWAITING_REMEDIATION,
    AWAITING_DECISION,
    APPROVED,
    /** The applicant can still appeal. */
    REJECTED,
    IN_APPEAL,
    REJECTED_FINAL,
    REJECTED_INCOMPLETE,
    WITHDRAWN;

    /** Whether anything can still happen. */
    public boolean isOpen() {
        return switch (this) {
            case CANCELLED_UNPAID, APPROVED, REJECTED_FINAL, REJECTED_INCOMPLETE, WITHDRAWN -> false;
            default -> true;
        };
    }
}
