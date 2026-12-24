package io.papertrail.applicant.domain;

/** Something the automatic check noticed. The process decides from which risk score on a person has to look. */
public enum Finding {
    /** The name isn't the one in the user's account. */
    NAME_DIFFERS(30),
    UNDER_AGE(40),
    REJECTED_BEFORE(30),
    /** A driving licence proves less than an identity card. Not enough for a manual check on its own. */
    WEAK_DOCUMENT(10),
    /** Another applicant uses the same identity document. */
    DOCUMENT_IN_USE(0),
    /** Another applicant has the same name and date of birth. */
    SAME_PERSON(0);

    private final int risk;

    Finding(int risk) {
        this.risk = risk;
    }

    int risk() {
        return risk;
    }

    boolean suggestsDuplicate() {
        return this == DOCUMENT_IN_USE || this == SAME_PERSON;
    }
}
