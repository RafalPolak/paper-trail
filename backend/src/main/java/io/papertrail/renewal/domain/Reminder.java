package io.papertrail.renewal.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/** What we did so that a holder knows about the end of their permit. There is one for each permit, ever. */
@Entity
@Table(name = "renewal_reminder")
public class Reminder {

    public enum Status {
        EMAILED,
        /** The address doesn't work. A clerk has to try something else. */
        RETURNED,
        REACHED,
        NOT_REACHED
    }

    @Id
    private UUID applicationId;

    private UUID scanId;

    @Enumerated(EnumType.STRING)
    private Status status;

    private Instant changedAt;

    /** Null until it is stored, which also tells Spring Data that the reminder is new. */
    @Version
    private Long version;

    protected Reminder() {}

    public Reminder(UUID applicationId, UUID scanId, boolean delivered, Instant now) {
        this.applicationId = applicationId;
        this.scanId = scanId;
        this.status = delivered ? Status.EMAILED : Status.RETURNED;
        this.changedAt = now;
    }

    /** After the email came back, a clerk tried something else. */
    public void recordContact(boolean reached, Instant now) {
        status = reached ? Status.REACHED : Status.NOT_REACHED;
        changedAt = now;
    }

    public UUID applicationId() {
        return applicationId;
    }

    public Status status() {
        return status;
    }

    public Instant changedAt() {
        return changedAt;
    }
}
