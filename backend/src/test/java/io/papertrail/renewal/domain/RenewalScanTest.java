package io.papertrail.renewal.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The numbers an administrator sees at the end of a scan. */
class RenewalScanTest {

    private static final Instant NOW = Instant.parse("2026-06-15T12:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(60);

    private final RenewalScan scan = new RenewalScan("adam", NOW);

    @Test
    void theResultIsKnownAtTheEnd() {
        scan.setFound(6);
        assertThat(scan.id()).isNotNull();
        assertThat(scan.startedBy()).isEqualTo("adam");
        assertThat(scan.startedAt()).isEqualTo(NOW);
        assertThat(scan.found()).isEqualTo(6);
        assertThat(scan.result()).isEmpty();
        var reached = reminder(false);
        reached.recordContact(true, LATER);
        var notReached = reminder(false);
        notReached.recordContact(false, LATER);

        assertThat(reached.status()).isEqualTo(Reminder.Status.REACHED);
        assertThat(notReached.status()).isEqualTo(Reminder.Status.NOT_REACHED);

        scan.finish(List.of(reminder(true), reminder(true), reminder(true), reached, reached, notReached), LATER);

        assertThat(scan.result()).contains(new RenewalScan.Result(3, 2, 1, LATER));
        assertThat(reached.changedAt()).isEqualTo(LATER);
    }

    @Test
    void anEmailThatCameBackIsOpenUntilAClerkHasTried() {
        assertThat(reminder(false).status()).isEqualTo(Reminder.Status.RETURNED);
        assertThat(reminder(true).status()).isEqualTo(Reminder.Status.EMAILED);
        assertThat(reminder(true).changedAt()).isEqualTo(NOW);
    }

    /** That is how a scan leaves out holders who already know. */
    @Test
    void aReminderBelongsToOneApplication() {
        var applicationId = UUID.randomUUID();

        assertThat(new Reminder(applicationId, scan.id(), true, NOW).applicationId()).isEqualTo(applicationId);
    }

    private Reminder reminder(boolean delivered) {
        return new Reminder(UUID.randomUUID(), scan.id(), delivered, NOW);
    }
}
