package io.papertrail.payment.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** The fee an applicant paid. */
@Entity
public class Payment {

    @Id
    private UUID id;

    private UUID applicationId;
    private long amount;
    private String receipt;
    private Instant paidAt;
    private Instant bookedAt;
    private Instant refundedAt;

    /** Null until it is stored, which also tells Spring Data that the payment is new. */
    @Version
    private Long version;

    protected Payment() {}

    /** @param amount in whole euros */
    public Payment(UUID applicationId, long amount, Instant now) {
        this.id = UUID.randomUUID();
        this.applicationId = applicationId;
        this.amount = amount;
        this.paidAt = now;
    }

    public void confirm(String receipt) {
        this.receipt = receipt;
    }

    /** From now on the money counts as income of the office. */
    public void book(Instant now) {
        bookedAt = now;
    }

    public void refund(Instant now) {
        refundedAt = now;
    }

    public long amount() {
        return amount;
    }

    public String receipt() {
        return receipt;
    }

    public Instant paidAt() {
        return paidAt;
    }

    public Optional<Instant> bookedAt() {
        return Optional.ofNullable(bookedAt);
    }

    public Optional<Instant> refundedAt() {
        return Optional.ofNullable(refundedAt);
    }
}
