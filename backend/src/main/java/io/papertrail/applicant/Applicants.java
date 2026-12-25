package io.papertrail.applicant;

/** What other modules may ask about applicants. */
public interface Applicants {

    /** Whether we know who this user is. Only then may they apply for permits. */
    boolean isVerified(String username);
}
