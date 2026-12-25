package io.papertrail.appeal.domain;

/** The votes so far. */
public record Tally(int uphold, int dismiss, int remand, int panelSize) {

    /** Whether more than half of the panel agrees. Then nobody has to wait for the rest. */
    public boolean hasMajority() {
        return Math.max(uphold, Math.max(dismiss, remand)) * 2 > panelSize;
    }
}
