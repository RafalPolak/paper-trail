package io.papertrail.permit;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/**
 * What the decision tables say about a project.
 *
 * @param fee in whole euros
 */
@Embeddable
public record Terms(@Enumerated(EnumType.STRING) RiskLevel riskLevel, long fee) {}
