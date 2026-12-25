package io.papertrail.documents.domain;

import io.papertrail.shared.ProblemException;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** How far clerks are with the documents of one application. */
@Entity
public class DocumentCheck {

    /** What a clerk's decision means for the process. */
    public enum Outcome {
        COMPLETE,
        ASK_AGAIN,
        GIVE_UP
    }

    @Id
    private UUID applicationId;

    private int round;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "document_check_problem", joinColumns = @JoinColumn(name = "application_id"))
    @Column(name = "type")
    @Enumerated(EnumType.STRING)
    private Set<DocumentType> problems = new HashSet<>();

    private String note;
    private String checkedBy;
    private Instant checkedAt;

    /** Null until it is stored, which also tells Spring Data that the check is new. */
    @Version
    private Long version;

    protected DocumentCheck() {}

    public DocumentCheck(UUID applicationId) {
        this.applicationId = applicationId;
        this.round = 1;
    }

    /** The automatic part: remembers what is missing before a clerk looks at the rest. */
    public void screen(Set<DocumentType> missing) {
        replaceProblems(missing);
    }

    /** @param problems documents that have to be sent again, including all that are missing */
    public Outcome decide(Set<DocumentType> problems, String note, int maxResubmissions, String clerk, Instant now) {
        if (!problems.containsAll(this.problems)) {
            throw ProblemException.invalid(
                    "DOCUMENTS_MISSING", "Some documents were never sent. You can't accept the application without them.");
        }
        if (!problems.isEmpty() && (note == null || note.isBlank())) {
            throw ProblemException.invalid("NOTE_MISSING", "Tell the applicant what is wrong with the documents.");
        }
        checkedBy = clerk;
        checkedAt = now;
        if (problems.isEmpty()) {
            return Outcome.COMPLETE;
        }
        replaceProblems(problems);
        this.note = note.strip();
        if (!isTryLeft(maxResubmissions)) {
            return Outcome.GIVE_UP;
        }
        // New uploads belong to the next round, next to the files this decision was about.
        round++;
        return Outcome.ASK_AGAIN;
    }

    public boolean isTryLeft(int maxResubmissions) {
        return round <= maxResubmissions;
    }

    private void replaceProblems(Set<DocumentType> newProblems) {
        problems.clear();
        problems.addAll(newProblems);
    }

    /** Starts with 1 and grows every time we ask the applicant for documents. */
    public int round() {
        return round;
    }

    /** While a clerk checks: missing documents. Afterwards: everything the applicant has to send. */
    public Set<DocumentType> problems() {
        return Set.copyOf(problems);
    }

    /** What the last clerk wrote to the applicant. */
    public Optional<String> note() {
        return Optional.ofNullable(note);
    }

    public Optional<String> checkedBy() {
        return Optional.ofNullable(checkedBy);
    }

    public Optional<Instant> checkedAt() {
        return Optional.ofNullable(checkedAt);
    }
}
