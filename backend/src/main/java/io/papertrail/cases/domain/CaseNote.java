package io.papertrail.cases.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.time.Instant;
import java.util.UUID;

/** Something a supervisor wrote about a case. The applicant can't see it. */
@Entity
public class CaseNote {

    public enum Kind {
        OVERDUE_CASE,
        MORATORIUM_AFFECTED,
        MORATORIUM_NOT_AFFECTED
    }

    @Id
    private UUID id;

    private UUID applicationId;

    @Enumerated(EnumType.STRING)
    private Kind kind;

    private String text;
    private String author;
    private Instant writtenAt;

    protected CaseNote() {}

    public CaseNote(UUID applicationId, Kind kind, String text, String author, Instant now) {
        this.id = UUID.randomUUID();
        this.applicationId = applicationId;
        this.kind = kind;
        this.text = text.strip();
        this.author = author;
        this.writtenAt = now;
    }

    public Kind kind() {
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
