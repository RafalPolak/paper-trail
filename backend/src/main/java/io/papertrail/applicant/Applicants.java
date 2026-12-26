package io.papertrail.applicant;

import java.util.Optional;

/** What other modules may ask about applicants. */
public interface Applicants {

    /** Whether we know who this user is. Only then may they apply for permits. */
    boolean isVerified(String username);

    /** Where a letter reaches this user, in one line. Empty without a profile. */
    Optional<String> postalAddress(String username);
}
