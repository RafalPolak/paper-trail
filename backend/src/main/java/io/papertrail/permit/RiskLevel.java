package io.papertrail.permit;

/** The result of the decision {@code risk-level} in {@code application-classification.dmn}. */
public enum RiskLevel {
    LOW,
    MEDIUM,
    HIGH;

    /** Nobody approves a risky project alone. */
    public boolean needsSecondSignature() {
        return this == HIGH;
    }
}
