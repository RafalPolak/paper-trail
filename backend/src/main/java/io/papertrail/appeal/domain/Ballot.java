package io.papertrail.appeal.domain;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;

/**
 * One vote.
 *
 * @param reason the applicant reads it, but not who wrote it
 */
@Embeddable
public record Ballot(@Enumerated(EnumType.STRING) Vote vote, String reason, Instant castAt) {}
