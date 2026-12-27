package io.papertrail.permit.domain;

import static io.papertrail.permit.ApplicationStatus.APPROVED;
import static io.papertrail.permit.ApplicationStatus.AWAITING_DECISION;
import static io.papertrail.permit.ApplicationStatus.AWAITING_DOCUMENTS;
import static io.papertrail.permit.ApplicationStatus.AWAITING_INSPECTION;
import static io.papertrail.permit.ApplicationStatus.AWAITING_PAYMENT;
import static io.papertrail.permit.ApplicationStatus.AWAITING_REMEDIATION;
import static io.papertrail.permit.ApplicationStatus.CANCELLED_UNPAID;
import static io.papertrail.permit.ApplicationStatus.IN_APPEAL;
import static io.papertrail.permit.ApplicationStatus.IN_DOCUMENT_CHECK;
import static io.papertrail.permit.ApplicationStatus.IN_REVIEW;
import static io.papertrail.permit.ApplicationStatus.REJECTED;
import static io.papertrail.permit.ApplicationStatus.REJECTED_FINAL;
import static io.papertrail.permit.ApplicationStatus.REJECTED_INCOMPLETE;
import static io.papertrail.permit.ApplicationStatus.SUBMITTED;
import static io.papertrail.permit.ApplicationStatus.WITHDRAWN;

import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.Decision;
import io.papertrail.permit.Permit;
import io.papertrail.permit.PermitCase;
import io.papertrail.permit.ProjectData;
import io.papertrail.permit.Terms;
import io.papertrail.shared.ProblemException;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A permit application from the first draft to the last decision. Its process moves it forward, but this class
 * decides which moves are possible.
 */
@Entity
public class PermitApplication {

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

    /** Null until it is submitted. */
    @Embedded
    private Terms terms;

    /** Null until someone decides. While a second signature is missing, applicants may not see it. */
    @Embedded
    private Decision decision;

    private Instant appealUntil;

    @Embedded
    private Permit permit;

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
        application.status = ApplicationStatus.DRAFT;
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

    public void setTerms(Terms terms) {
        this.terms = terms;
    }

    public void moveTo(ApplicationStatus next) {
        if (!next().contains(next)) {
            throw new IllegalStateException("%s can't go from %s to %s".formatted(reference, status, next));
        }
        status = next;
    }

    /** Which status may follow. A model that breaks this is wrong, so the transaction fails. */
    private Set<ApplicationStatus> next() {
        return switch (status) {
            case DRAFT -> Set.of(SUBMITTED);
            case SUBMITTED -> Set.of(AWAITING_PAYMENT);
            case AWAITING_PAYMENT -> Set.of(IN_DOCUMENT_CHECK, CANCELLED_UNPAID, WITHDRAWN);
            case IN_DOCUMENT_CHECK -> Set.of(AWAITING_DOCUMENTS, IN_REVIEW, REJECTED_INCOMPLETE, WITHDRAWN);
            case AWAITING_DOCUMENTS -> Set.of(IN_DOCUMENT_CHECK, REJECTED_INCOMPLETE, WITHDRAWN);
            // After the inspection, the departments may still be busy.
            case IN_REVIEW -> Set.of(AWAITING_INSPECTION, AWAITING_DECISION, WITHDRAWN);
            case AWAITING_INSPECTION -> Set.of(AWAITING_REMEDIATION, IN_REVIEW, WITHDRAWN);
            case AWAITING_REMEDIATION -> Set.of(AWAITING_INSPECTION, IN_REVIEW, WITHDRAWN);
            case AWAITING_DECISION -> Set.of(APPROVED, REJECTED);
            case REJECTED -> Set.of(IN_APPEAL, REJECTED_FINAL);
            case IN_APPEAL -> Set.of(APPROVED, AWAITING_DECISION, REJECTED_FINAL);
            case APPROVED, REJECTED_FINAL, REJECTED_INCOMPLETE, CANCELLED_UNPAID, WITHDRAWN -> Set.of();
        };
    }

    public boolean isWithdrawable() {
        return next().contains(WITHDRAWN);
    }

    public void decide(boolean approved, String reason, String officer, Instant now) {
        decision = new Decision(approved, reason, officer, now, null);
    }

    /** A supervisor confirms the approval, or refuses it. */
    public void sign(boolean confirmed, String refusal, String supervisor) {
        decision = decision.sign(confirmed, refusal, supervisor);
    }

    public void allowAppeal(Instant until) {
        appealUntil = until;
    }

    /** Empty if an appeal isn't possible, or not any more. */
    public Optional<Instant> appealUntil() {
        return Optional.ofNullable(appealUntil).filter(until -> status == REJECTED);
    }

    /** @param number running number, becomes part of the number on the permit */
    public void issuePermit(long number, LocalDate today, Period validity) {
        permit = new Permit("BP-%d-%06d".formatted(today.getYear(), number), today, today.plus(validity));
    }

    private void requireDraft() {
        if (status != ApplicationStatus.DRAFT) {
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

    public Optional<Terms> terms() {
        return Optional.ofNullable(terms);
    }

    public Optional<Decision> decision() {
        return Optional.ofNullable(decision);
    }

    /** The decision as soon as the applicant may know it. */
    public Optional<Decision> announcedDecision() {
        // After an appeal, a rejected project may be approved, or wait for another decision.
        return decision().filter(made -> made.approved()
                ? status == APPROVED
                : Set.of(REJECTED, IN_APPEAL, REJECTED_FINAL).contains(status));
    }

    public Optional<Permit> permit() {
        return Optional.ofNullable(permit);
    }

    /** The view of this application for other modules. */
    public PermitCase toCase() {
        return new PermitCase(
                id,
                reference,
                status,
                project,
                new PermitCase.Applicant(applicant.username(), applicant.name(), applicant.email()),
                createdAt,
                terms(),
                decision(),
                permit());
    }
}
