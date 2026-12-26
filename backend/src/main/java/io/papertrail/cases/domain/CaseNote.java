package io.papertrail.cases.domain;

import io.papertrail.cases.NoteKind;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.time.Instant;
import java.util.UUID;

/** Something staff wrote about a case. The applicant can't see it. */
@Entity
public class CaseNote {

    @Id
    private UUID id;

    private UUID applicationId;

    @Enumerated(EnumType.STRING)
    private NoteKind kind;

    private String text;
    private String author;
    private Instant writtenAt;

    protected CaseNote() {}

    public CaseNote(UUID applicationId, NoteKind kind, String text, String author, Instant now) {
        this.id = UUID.randomUUID();
        this.applicationId = applicationId;
        this.kind = kind;
        this.text = text.strip();
        this.author = author;
        this.writtenAt = now;
    }

    public NoteKind kind() {
        return kind;
    }

    public String text() {
        return text;
    }

    public String author() {
        return author;
    }

    public Instant writtenAt() {
        return writtenAt;
    }
}
