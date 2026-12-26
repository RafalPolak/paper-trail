package io.papertrail.renewal.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/** One search for permits that expire soon, and what came out of it. */
@Entity
public class RenewalScan {

    /**
     * How a scan ended.
     *
     * @param reached holders that a clerk reached after their email came back
     */
    public record Result(int emailed, int reached, int notReached, Instant finishedAt) {}

    @Id
    private UUID id;

    private String startedBy;
    private Instant startedAt;
    private int found;
    private Integer emailed;
    private Integer reached;
    private Integer notReached;
    private Instant finishedAt;

    /** Null until it is stored, which also tells Spring Data that the scan is new. */
    @Version
    private Long version;

    protected RenewalScan() {}

    public RenewalScan(String startedBy, Instant now) {
        this.id = UUID.randomUUID();
        this.startedBy = startedBy;
        this.startedAt = now;
    }

    public void setFound(int found) {
        this.found = found;
    }

    public void finish(Collection<Reminder> reminders, Instant now) {
        emailed = count(reminders, Reminder.Status.EMAILED);
        reached = count(reminders, Reminder.Status.REACHED);
        notReached = count(reminders, Reminder.Status.NOT_REACHED);
        finishedAt = now;
    }

    private static int count(Collection<Reminder> reminders, Reminder.Status status) {
        return (int) reminders.stream().filter(reminder -> reminder.status() == status).count();
    }

    public UUID id() {
        return id;
    }

    public String startedBy() {
        return startedBy;
    }

    public Instant startedAt() {
        return startedAt;
    }

    public int found() {
        return found;
    }

    /** Empty while emails are being sent or clerks are still trying. */
    public Optional<Result> result() {
        return Optional.ofNullable(finishedAt).map(end -> new Result(emailed, reached, notReached, end));
    }
}
