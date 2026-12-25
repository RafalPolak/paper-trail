package io.papertrail.permit;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/**
 * What the applicant wants to build, and where.
 *
 * @param estimatedCost in whole euros
 */
@Embeddable
public record ProjectData(
        @Enumerated(EnumType.STRING) PermitType permitType,
        String siteAddress,
        @Enumerated(EnumType.STRING) Region region,
        String description,
        long estimatedCost,
        boolean heritageZone,
        boolean floodZone) {}
