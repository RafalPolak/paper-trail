package io.papertrail.permit.domain;

import static io.papertrail.permit.ApplicationStatus.AWAITING_DECISION;
import static io.papertrail.permit.ApplicationStatus.AWAITING_DOCUMENTS;
import static io.papertrail.permit.ApplicationStatus.AWAITING_INSPECTION;
import static io.papertrail.permit.ApplicationStatus.AWAITING_REMEDIATION;
import static io.papertrail.permit.ApplicationStatus.DRAFT;
import static io.papertrail.permit.ApplicationStatus.IN_DOCUMENT_CHECK;
import static io.papertrail.permit.ApplicationStatus.IN_REVIEW;
import static io.papertrail.permit.ApplicationStatus.REJECTED_INCOMPLETE;
import static io.papertrail.permit.ApplicationStatus.SUBMITTED;

import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.ProjectData;
import io.papertrail.shared.ProblemException;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Entity
public class PermitApplication {

    /** Which status may follow which. A model that breaks this is wrong, so the transaction fails. */
    private static final Map<ApplicationStatus, Set<ApplicationStatus>> NEXT = Map.of(
            DRAFT, Set.of(SUBMITTED),
            SUBMITTED, Set.of(IN_DOCUMENT_CHECK),
            IN_DOCUMENT_CHECK, Set.of(AWAITING_DOCUMENTS, IN_REVIEW, REJECTED_INCOMPLETE),
            AWAITING_DOCUMENTS, Set.of(IN_DOCUMENT_CHECK, REJECTED_INCOMPLETE),
            IN_REVIEW, Set.of(AWAITING_INSPECTION),
            AWAITING_INSPECTION, Set.of(AWAITING_REMEDIATION, AWAITING_DECISION),
            AWAITING_REMEDIATION, Set.of(AWAITING_INSPECTION, AWAITING_DECISION),
            AWAITING_DECISION, Set.of(),
            REJECTED_INCOMPLETE, Set.of());

    @Id
    private UUID id;

    private String reference;

    @Embedded
    private Contact applicant;

    @Embedded
    private ProjectData project;

    @Enumerated(EnumType.STRING)
    private ApplicationStatus status;

    private Instant createdAt;

    /** Null until it is stored, which also tells Spring Data that the application is new. */
    @Version
    private Long version;

    protected PermitApplication() {}

    /** @param number running number, becomes part of the reference people see */
    public static PermitApplication draft(long number, Contact applicant, ProjectData project, Instant now) {
        if (applicant.email() == null) {
            throw ProblemException.conflict(
                    "EMAIL_MISSING", "Add an email address to your account first, so we can reach you.");
        }
        var application = new PermitApplication();
        application.id = UUID.randomUUID();
        application.reference = "PT-%d-%06d".formatted(now.atOffset(ZoneOffset.UTC).getYear(), number);
        application.applicant = applicant;
        application.project = project;
        application.status = DRAFT;
        application.createdAt = now;
        return application;
    }

    public void change(ProjectData project) {
        requireDraft();
        this.project = project;
    }

    public void submit() {
        requireDraft();
        moveTo(SUBMITTED);
    }

    public void moveTo(ApplicationStatus next) {
        if (!NEXT.get(status).contains(next)) {
            throw new IllegalStateException("%s can't go from %s to %s".formatted(reference, status, next));
        }
        status = next;
    }

    private void requireDraft() {
        if (status != DRAFT) {
            throw ProblemException.conflict(
                    "ALREADY_SUBMITTED", "This application is already submitted. You can't change it any more.");
        }
    }

    public boolean belongsTo(String username) {
        return applicant.username().equals(username);
    }

    public UUID id() {
        return id;
    }

    public String reference() {
        return reference;
    }

    public Contact applicant() {
        return applicant;
    }

    public ProjectData project() {
        return project;
    }

    public ApplicationStatus status() {
        return status;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
