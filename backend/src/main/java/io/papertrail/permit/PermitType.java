package io.papertrail.permit;

/** What an applicant wants to do. The risk, the fee and the documents we need all depend on it. */
public enum PermitType {
    NEW_BUILDING,
    EXTENSION,
    RENOVATION,
    DEMOLITION
}
