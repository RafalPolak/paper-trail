package io.papertrail.permit;

import java.util.UUID;

/** What other modules may know about an application. */
public record PermitCase(
        UUID id, String reference, ApplicationStatus status, ProjectData project, Applicant applicant) {

    public record Applicant(String username, String name, String email) {}

    public boolean belongsTo(String username) {
        return applicant.username().equals(username);
    }
}
