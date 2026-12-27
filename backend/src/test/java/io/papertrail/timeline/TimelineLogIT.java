package io.papertrail.timeline;

import static org.assertj.core.api.Assertions.assertThat;

import io.papertrail.support.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.transaction.support.TransactionTemplate;

/** The log repeats the timeline, and only what really happened. */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class TimelineLogIT {

    private final String caseId = UUID.randomUUID().toString();

    @Autowired
    Timeline timeline;

    @Autowired
    TransactionTemplate transaction;

    @Test
    void whatHappenedToACaseIsInTheLog(CapturedOutput output) {
        transaction.executeWithoutResult(_ -> {
            timeline.record(caseId, "FEE_PAID", "alice");
            timeline.recordInternally(caseId, "DECISION_MADE", "oscar");
            assertThat(output).as("before the commit").doesNotContain(caseId);
        });

        assertThat(output).contains(
                "Case %s: FEE_PAID by alice".formatted(caseId), "Case %s: DECISION_MADE by oscar".formatted(caseId));
    }

    @Test
    void whatWasRolledBackIsNot(CapturedOutput output) {
        transaction.executeWithoutResult(status -> {
            timeline.record(caseId, "FEE_PAID", "alice");
            status.setRollbackOnly();
        });

        assertThat(timeline.of(caseId)).isEmpty();
        assertThat(output).doesNotContain(caseId);
    }
}
