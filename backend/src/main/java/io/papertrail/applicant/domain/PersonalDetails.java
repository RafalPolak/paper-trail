package io.papertrail.applicant.domain;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.LocalDate;
import java.util.Locale;

/**
 * What applicants tell us about themselves.
 *
 * @param documentNumber stored in upper case and without separators, so the same document always looks the same
 */
@Embeddable
public record PersonalDetails(
        String fullName,
        LocalDate dateOfBirth,
        String street,
        String postalCode,
        String city,
        @Enumerated(EnumType.STRING) DocumentType documentType,
        String documentNumber) {

    public PersonalDetails {
        fullName = fullName.strip();
        documentNumber = documentNumber.replaceAll("[ -]", "").toUpperCase(Locale.ROOT);
    }
}
