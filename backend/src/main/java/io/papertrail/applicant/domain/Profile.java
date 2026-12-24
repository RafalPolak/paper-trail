package io.papertrail.applicant.domain;

import io.papertrail.shared.ProblemException;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** An applicant and the state of their verification. Everyone has at most one profile. */
@Entity
@Table(name = "applicant")
public class Profile {

    @Id
    private UUID id;

    private String reference;

    @Embedded
    private Account account;

    @Embedded
    private PersonalDetails details;

    private Instant submittedAt;
    private int attempt;

    @Enumerated(EnumType.STRING)
    private VerificationStatus status;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "applicant_finding", joinColumns = @JoinColumn(name = "applicant_id"))
    @Column(name = "finding")
    @Enumerated(EnumType.STRING)
    private Set<Finding> findings = new HashSet<>();

    private String rejectionReason;
    private String checkedBy;
    private Instant decidedAt;

    /** Null until it is stored, which also tells Spring Data that the profile is new. */
    @Version
    private Long version;

    protected Profile() {}

    /** @param number running number, becomes part of the reference people see */
    public static Profile submit(long number, Account account, PersonalDetails details, Instant now) {
        var profile = new Profile();
        profile.id = UUID.randomUUID();
        profile.reference = "AP-%d-%06d".formatted(now.atOffset(ZoneOffset.UTC).getYear(), number);
        profile.startVerification(account, details, now);
        return profile;
    }

    /** Applicants may correct their details after a rejection, as often as they need. */
    public void resubmit(Account account, PersonalDetails details, Instant now) {
        switch (status) {
            case IN_VERIFICATION -> throw ProblemException.conflict(
                    "VERIFICATION_RUNNING", "We are already checking your details. You can't change them right now.");
            case VERIFIED -> throw ProblemException.conflict(
                    "ALREADY_VERIFIED", "Your identity is already verified. There is nothing left to do.");
            case REJECTED -> startVerification(account, details, now);
        }
    }

    private void startVerification(Account account, PersonalDetails details, Instant now) {
        if (account.email() == null) {
            throw ProblemException.conflict(
                    "EMAIL_MISSING", "Add an email address to your account first, so we can reach you.");
        }
        if (!details.dateOfBirth().isBefore(LocalDate.ofInstant(now, ZoneOffset.UTC))) {
            throw ProblemException.invalid("DATE_OF_BIRTH_IN_FUTURE", "Your date of birth has to be in the past.");
        }
        this.account = account;
        this.details = details;
        submittedAt = now;
        attempt++;
        status = VerificationStatus.IN_VERIFICATION;
        findings.clear();
        rejectionReason = null;
        checkedBy = null;
        decidedAt = null;
    }

    public void record(PreCheck preCheck) {
        findings.addAll(preCheck.findings());
    }

    /** A clerk vouches for the applicant. The process activates them right after. */
    public void confirmIdentity(String clerk) {
        requireRunningVerification();
        checkedBy = clerk;
    }

    public void verify(Instant now) {
        requireRunningVerification();
        status = VerificationStatus.VERIFIED;
        decidedAt = now;
    }

    public void reject(String reason, String clerk, Instant now) {
        requireRunningVerification();
        if (reason == null || reason.isBlank()) {
            throw ProblemException.invalid("REASON_MISSING", "Tell the applicant why you couldn't confirm their identity.");
        }
        status = VerificationStatus.REJECTED;
        rejectionReason = reason.strip();
        checkedBy = clerk;
        decidedAt = now;
    }

    private void requireRunningVerification() {
        if (status != VerificationStatus.IN_VERIFICATION) {
            throw ProblemException.conflict("VERIFICATION_FINISHED", "Someone has already decided this.");
        }
    }

    public UUID id() {
        return id;
    }

    public String reference() {
        return reference;
    }

    public Account account() {
        return account;
    }

    public PersonalDetails details() {
        return details;
    }

    public Instant submittedAt() {
        return submittedAt;
    }

    /** How often the applicant has sent their details, starting with 1. */
    public int attempt() {
        return attempt;
    }

    public VerificationStatus status() {
        return status;
    }

    public Set<Finding> findings() {
        return Set.copyOf(findings);
    }

    public Optional<String> rejectionReason() {
        return Optional.ofNullable(rejectionReason);
    }

    /** The clerk who decided. Empty while nobody has, and for applicants who passed the automatic check. */
    public Optional<String> checkedBy() {
        return Optional.ofNullable(checkedBy);
    }

    public Optional<Instant> decidedAt() {
        return Optional.ofNullable(decidedAt);
    }
}
