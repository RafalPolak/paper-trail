package io.papertrail.timeline.internal;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

/** One line of a timeline. Nobody changes it afterwards, so it has no version. */
@Entity
class CaseEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String caseId;
    private String type;
    private String actor;
    private Instant occurredAt;
    private boolean internal;

    protected CaseEvent() {}

    CaseEvent(String caseId, String type, String actor, Instant occurredAt, boolean internal) {
        this.caseId = caseId;
        this.type = type;
        this.actor = actor;
        this.occurredAt = occurredAt;
        this.internal = internal;
    }

    String type() {
        return type;
    }

    String actor() {
        return actor;
    }

    Instant occurredAt() {
        return occurredAt;
    }

    boolean isInternal() {
        return internal;
    }
}
