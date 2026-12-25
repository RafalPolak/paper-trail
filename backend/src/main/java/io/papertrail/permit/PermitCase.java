package io.papertrail.permit;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * What other modules may know about an application.
 *
 * @param terms known as soon as it is submitted
 */
public record PermitCase(
        UUID id,
        String reference,
        ApplicationStatus status,
        ProjectData project,
        Applicant applicant,
        Instant createdAt,
        Optional<Terms> terms,
        Optional<Decision> decision,
        Optional<Permit> permit) {

    public record Applicant(String username, String name, String email) {}

    public boolean belongsTo(String username) {
        return applicant.username().equals(username);
    }
}
