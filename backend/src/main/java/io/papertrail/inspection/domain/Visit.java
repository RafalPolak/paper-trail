package io.papertrail.inspection.domain;

import io.papertrail.shared.ProblemException;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** One visit to the site, from the appointment to the result. */
@Entity
public class Visit {

    /** Catches typing mistakes in the date. */
    private static final Duration LATEST = Duration.ofDays(60);

    @Id
    private UUID id;

    private UUID applicationId;
    private int number;
    private String inspector;
    private Instant visitAt;

    @Enumerated(EnumType.STRING)
    private Outcome outcome;

    private String report;
    private boolean structuralConcern;
    private boolean safetyHazard;
    private Instant recordedAt;
    private String engineer;
    private String assessment;
    private Instant reviewedAt;

    /** Null until it is stored, which also tells Spring Data that the visit is new. */
    @Version
    private Long version;

    protected Visit() {}

    /** @param number starts with 1 for every application */
    public static Visit schedule(UUID applicationId, int number, String inspector, Instant visitAt, Instant now) {
        if (!visitAt.isAfter(now)) {
            throw ProblemException.invalid("VISIT_IN_THE_PAST", "Choose a date in the future.");
        }
        if (visitAt.isAfter(now.plus(LATEST))) {
            throw ProblemException.invalid("VISIT_TOO_LATE", "Choose a date within the next 60 days.");
        }
        var visit = new Visit();
        visit.id = UUID.randomUUID();
        visit.applicationId = applicationId;
        visit.number = number;
        visit.inspector = inspector;
        visit.visitAt = visitAt;
        return visit;
    }

    public void record(
            Outcome outcome, String report, boolean structuralConcern, boolean safetyHazard, Instant now) {
        if (isRecorded()) {
            throw ProblemException.conflict("VISIT_ALREADY_RECORDED", "The result of this visit is already recorded.");
        }
        if (safetyHazard && outcome == Outcome.PASS) {
            throw ProblemException.invalid(
                    "HAZARD_CANNOT_PASS", "A site with a safety hazard can't pass. Choose another result.");
        }
        this.outcome = outcome;
        this.report = report.strip();
        this.structuralConcern = structuralConcern;
        this.safetyHazard = safetyHazard;
        recordedAt = now;
    }

    /** An engineer who finds the structure unsafe overrules the inspector. */
    public void review(boolean safe, String assessment, String engineer, Instant now) {
        if (!safe) {
            outcome = Outcome.FAIL;
        }
        this.assessment = assessment.strip();
        this.engineer = engineer;
        reviewedAt = now;
    }

    public boolean isRecorded() {
        return outcome != null;
    }

    public UUID id() {
        return id;
    }

    public int number() {
        return number;
    }

    public String inspector() {
        return inspector;
    }

    public Instant visitAt() {
        return visitAt;
    }

    public Optional<Outcome> outcome() {
        return Optional.ofNullable(outcome);
    }

    /** What the inspector found. The applicant reads it. */
    public Optional<String> report() {
        return Optional.ofNullable(report);
    }

    public boolean hasStructuralConcern() {
        return structuralConcern;
    }

    public boolean hasSafetyHazard() {
        return safetyHazard;
    }

    public Optional<Instant> recordedAt() {
        return Optional.ofNullable(recordedAt);
    }

    public Optional<String> engineer() {
        return Optional.ofNullable(engineer);
    }

    /** What the engineer found. The applicant reads it. */
    public Optional<String> assessment() {
        return Optional.ofNullable(assessment);
    }

    public Optional<Instant> reviewedAt() {
        return Optional.ofNullable(reviewedAt);
    }
}
