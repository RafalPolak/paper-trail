package io.papertrail.permit;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;

/** The permit an approved application leads to. */
@Embeddable
public record Permit(
        @Column(name = "permit_number") String number,
        @Column(name = "permit_issued_on") LocalDate issuedOn,
        @Column(name = "permit_expires_on") LocalDate expiresOn) {}
