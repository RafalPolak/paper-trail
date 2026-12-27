package io.papertrail.applicant.domain;

import java.time.Instant;
import java.time.LocalDate;

/** Profiles for tests. Each has just enough details for its purpose. */
final class TestProfiles {

    static final Instant NOW = Instant.parse("2026-06-15T12:00:00Z");
    static final LocalDate TODAY = LocalDate.of(2026, 6, 15);
    static final Account ALICE = new Account("alice", "Alice Applicant", "alice@paper-trail.example");

    private TestProfiles() {}

    static PersonalDetails details(String fullName, LocalDate dateOfBirth, DocumentType documentType) {
        return new PersonalDetails(
                fullName, dateOfBirth, "12 Mill Lane", "10115", "Riverton", documentType, "id-482 913");
    }

    static PersonalDetails details() {
        return details("Alice Applicant", LocalDate.of(1988, 4, 12), DocumentType.IDENTITY_CARD);
    }

    static Profile submitted(PersonalDetails details) {
        return Profile.submit(7, ALICE, details, NOW);
    }
}
