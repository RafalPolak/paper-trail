package io.papertrail.appeal.domain;

/** What a member of the panel, or the chair, wants to happen. */
public enum Vote {
    UPHOLD(Outcome.UPHELD),
    DISMISS(Outcome.DISMISSED),
    REMAND(Outcome.REMANDED);

    private final Outcome outcome;

    Vote(Outcome outcome) {
        this.outcome = outcome;
    }

    public Outcome outcome() {
        return outcome;
    }
}
