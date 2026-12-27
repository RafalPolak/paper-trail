package io.papertrail.enquiry.domain;

import io.papertrail.shared.ProblemException;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

/** A question from an applicant. It gets exactly one answer. */
@Entity
public class Enquiry {

    @Id
    private UUID id;

    private String reference;

    @Embedded
    private Applicant applicant;

    private String subject;
    private String question;
    private Instant submittedAt;

    @Enumerated(EnumType.STRING)
    private EnquiryStatus status;

    private String answer;
    private String answeredBy;
    private Instant answeredAt;

    /** Null until it is stored, which also tells Spring Data that the enquiry is new. */
    @Version
    private Long version;

    protected Enquiry() {}

    /** @param number running number, becomes part of the reference people see */
    public static Enquiry submit(long number, Applicant applicant, String subject, String question, Instant now) {
        if (applicant.email() == null) {
            throw ProblemException.conflict(
                    "EMAIL_MISSING", "Add an email address to your account first, so we can answer you.");
        }
        var enquiry = new Enquiry();
        enquiry.id = UUID.randomUUID();
        enquiry.reference = "EN-%d-%06d".formatted(now.atOffset(ZoneOffset.UTC).getYear(), number);
        enquiry.applicant = applicant;
        enquiry.subject = subject;
        enquiry.question = question;
        enquiry.submittedAt = now;
        enquiry.status = EnquiryStatus.OPEN;
        return enquiry;
    }

    public void answer(String text, String clerk, Instant now) {
        if (status != EnquiryStatus.OPEN) {
            throw ProblemException.conflict("ENQUIRY_ALREADY_ANSWERED", "This enquiry already has an answer.");
        }
        answer = text;
        answeredBy = clerk;
        answeredAt = now;
        status = EnquiryStatus.ANSWERED;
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

    public Applicant applicant() {
        return applicant;
    }

    public String subject() {
        return subject;
    }

    public String question() {
        return question;
    }

    public Instant submittedAt() {
        return submittedAt;
    }

    public EnquiryStatus status() {
        return status;
    }

    public Optional<String> answer() {
        return Optional.ofNullable(answer);
    }

    public Optional<String> answeredBy() {
        return Optional.ofNullable(answeredBy);
    }

    public Optional<Instant> answeredAt() {
        return Optional.ofNullable(answeredAt);
    }
}
