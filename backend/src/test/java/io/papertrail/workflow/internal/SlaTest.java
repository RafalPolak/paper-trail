package io.papertrail.workflow.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.impl.util.ClockUtil;

/** Deadlines come from the configuration, and a missing one is noticed. */
class SlaTest {

    private final Sla sla = new Sla(new SlaProperties(Map.of("payment", Duration.ofDays(7))));

    @AfterEach
    void resetClock() {
        ClockUtil.reset();
    }

    @Test
    void timersGetAnIsoDuration() {
        assertThat(sla.duration("payment")).isEqualTo("PT168H");
    }

    @Test
    void dueDatesFollowTheEngineClock() {
        ClockUtil.setCurrentTime(Date.from(Instant.parse("2026-01-01T00:00:00Z")));

        assertThat(sla.dueDate("payment")).isEqualTo(Date.from(Instant.parse("2026-01-08T00:00:00Z")));
    }

    @Test
    void aMissingDeadlineIsReportedByName() {
        assertThatThrownBy(() -> sla.duration("typo")).hasMessageContaining("papertrail.sla.typo");
    }
}
