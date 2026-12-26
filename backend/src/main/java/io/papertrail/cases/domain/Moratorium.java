package io.papertrail.cases.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.Instant;
import java.util.UUID;

/** A pause announced for certain projects, such as "no new buildings near the river until the dam is repaired". */
@Entity
public class Moratorium {

    @Id
    private UUID id;

    private String reason;
    private String declaredBy;
    private Instant declaredAt;

    protected Moratorium() {}

    public Moratorium(String reason, String declaredBy, Instant now) {
        this.id = UUID.randomUUID();
        this.reason = reason.strip();
        this.declaredBy = declaredBy;
        this.declaredAt = now;
    }

    public UUID id() {
        return id;
    }

    public String reason() {
        return reason;
    }

    public String declaredBy() {
        return declaredBy;
    }

    public Instant declaredAt() {
        return declaredAt;
    }
}
