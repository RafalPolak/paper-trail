package io.papertrail.notification.internal;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Remembers what was sent, so that a retried process step doesn't send it again. */
@Entity
@Table(name = "notification")
class SentNotification {

    @Id
    private String dedupeKey;

    private String recipient;
    private String subject;
    private Instant sentAt;

    protected SentNotification() {}

    SentNotification(String dedupeKey, String recipient, String subject, Instant sentAt) {
        this.dedupeKey = dedupeKey;
        this.recipient = recipient;
        this.subject = subject;
        this.sentAt = sentAt;
    }
}
