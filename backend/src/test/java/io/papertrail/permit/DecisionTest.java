package io.papertrail.permit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Who may sign, and when a decision needs a reason. */
class DecisionTest {

    private static final Instant NOW = Instant.parse("2026-06-15T12:00:00Z");

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void aRejectionNeedsAReason(String nothing) {
        assertThatThrownBy(() -> new Decision(false, nothing, "oscar", NOW, null)).hasMessageContaining("Tell the applicant");

        assertThat(new Decision(true, nothing, "oscar", NOW, null).reason()).isNull();
        assertThat(new Decision(false, " Too high. ", "oscar", NOW, null).reason()).isEqualTo("Too high.");
    }

    @Test
    void aSupervisorConfirmsAnApproval() {
        var signed = new Decision(true, "Fine.", "oscar", NOW, null).sign(true, null, "sam");

        assertThat(signed).isEqualTo(new Decision(true, "Fine.", "oscar", NOW, "sam"));
    }

    @Test
    void aSupervisorWhoRefusesHasToSayWhy() {
        var approval = new Decision(true, "Fine.", "oscar", NOW, null);

        assertThatThrownBy(() -> approval.sign(false, null, "sam")).hasMessageContaining("Tell the applicant");
        assertThat(approval.sign(false, "Too close to the river.", "sam"))
                .isEqualTo(new Decision(false, "Too close to the river.", "oscar", NOW, "sam"));
    }

    @Test
    void nobodySignsTheirOwnApproval() {
        var approval = new Decision(true, null, "oscar", NOW, null);

        assertThatThrownBy(() -> approval.sign(true, null, "oscar")).hasMessageContaining("Someone else has to sign");
    }

    @Test
    void onlyRiskyProjectsNeedASecondSignature() {
        assertThat(RiskLevel.values()).filteredOn(RiskLevel::needsSecondSignature).containsExactly(RiskLevel.HIGH);
    }
}
