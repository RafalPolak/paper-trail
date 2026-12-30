package io.papertrail.inspection.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Dates that make sense, results that fit together, and the engineer who has the last word. */
class VisitTest {

    private static final Instant NOW = Instant.parse("2026-06-15T12:00:00Z");
    private static final Instant TOMORROW = NOW.plus(Duration.ofDays(1));

    @Test
    void anAppointmentHasNoResultYet() {
        var visit = scheduled(TOMORROW);

        assertThat(visit.id()).isNotNull();
        assertThat(visit.visitAt()).isEqualTo(TOMORROW);
        assertThat(visit.inspector()).isEqualTo("ivan");
        assertThat(visit.number()).isEqualTo(1);
        assertThat(visit.isRecorded()).isFalse();
        assertThat(visit.recordedAt()).isEmpty();
    }

    @Test
    void visitsAreInTheNearFuture() {
        assertThatThrownBy(() -> scheduled(NOW)).hasMessageContaining("in the future");
        assertThat(scheduled(NOW.plusSeconds(1)).visitAt()).isAfter(NOW);
        assertThat(scheduled(NOW.plus(Duration.ofDays(60))).visitAt()).isAfter(NOW);
        assertThatThrownBy(() -> scheduled(NOW.plus(Duration.ofDays(60)).plusSeconds(1)))
                .hasMessageContaining("within the next 60 days");
    }

    @Test
    void theResultIsRecordedOnce() {
        var visit = scheduled(TOMORROW);

        visit.record(Outcome.REMEDIABLE, " The railing is loose. ", true, false, TOMORROW);

        assertThat(visit.outcome()).contains(Outcome.REMEDIABLE);
        assertThat(visit.report()).contains("The railing is loose.");
        assertThat(visit.hasStructuralConcern()).isTrue();
        assertThat(visit.hasSafetyHazard()).isFalse();
        assertThat(visit.recordedAt()).contains(TOMORROW);
        assertThat(visit.isRecorded()).isTrue();
        assertThatThrownBy(() -> visit.record(Outcome.PASS, "All fine now.", false, false, TOMORROW))
                .hasMessageContaining("already recorded");
    }

    @Test
    void aHazardousSiteCannotPass() {
        var visit = scheduled(TOMORROW);

        assertThatThrownBy(() -> visit.record(Outcome.PASS, "Gas leak in the cellar.", false, true, TOMORROW))
                .hasMessageContaining("can't pass");
        assertThat(visit.isRecorded()).isFalse();

        visit.record(Outcome.FAIL, "Gas leak in the cellar.", false, true, TOMORROW);
        assertThat(visit.hasSafetyHazard()).isTrue();
        assertThat(visit.hasStructuralConcern()).isFalse();
    }

    @ParameterizedTest
    @EnumSource(Outcome.class)
    void aSafeStructureKeepsTheResultOfTheInspector(Outcome outcome) {
        var visit = scheduled(TOMORROW);
        visit.record(outcome, "Cracks in the wall.", true, false, TOMORROW);

        visit.review(true, " Only the plaster. ", "erin", TOMORROW.plusSeconds(60));

        assertThat(visit.outcome()).contains(outcome);
        assertThat(visit.assessment()).contains("Only the plaster.");
        assertThat(visit.engineer()).contains("erin");
        assertThat(visit.reviewedAt()).contains(TOMORROW.plusSeconds(60));
    }

    @ParameterizedTest
    @EnumSource(Outcome.class)
    void anUnsafeStructureAlwaysFails(Outcome outcome) {
        var visit = scheduled(TOMORROW);
        visit.record(outcome, "Cracks in the wall.", true, false, TOMORROW);

        visit.review(false, "The wall is about to collapse.", "erin", TOMORROW);

        assertThat(visit.outcome()).contains(Outcome.FAIL);
    }

    private static Visit scheduled(Instant visitAt) {
        return Visit.schedule(UUID.randomUUID(), 1, "ivan", visitAt, NOW);
    }
}
