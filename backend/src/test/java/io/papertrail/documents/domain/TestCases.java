package io.papertrail.documents.domain;

import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.PermitCase;
import io.papertrail.permit.PermitType;
import io.papertrail.permit.ProjectData;
import io.papertrail.permit.Region;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Applications in any status, without a database. */
final class TestCases {

    static final UUID ID = UUID.randomUUID();
    static final Instant NOW = Instant.parse("2026-06-15T12:00:00Z");

    private TestCases() {}

    static ProjectData project(PermitType type, boolean heritageZone) {
        return new ProjectData(type, "12 Mill Lane", Region.NORTH, "New windows.", 48_000, heritageZone, false);
    }

    /** A renovation, which needs a proof of ownership and photos. */
    static PermitCase renovation(ApplicationStatus status) {
        return new PermitCase(
                ID,
                "PT-2026-000001",
                status,
                project(PermitType.RENOVATION, false),
                new PermitCase.Applicant("alice", "Alice", "alice@paper-trail.example"),
                NOW,
                Optional.empty(),
                Optional.empty(),
                Optional.empty());
    }

    static Document document(DocumentType type, int round) {
        var document = new Document(ID, type, round);
        document.setContent(type + "-" + round + ".pdf", 100, "key", NOW);
        return document;
    }
}
