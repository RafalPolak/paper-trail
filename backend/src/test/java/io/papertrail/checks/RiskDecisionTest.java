package io.papertrail.checks;

import static org.assertj.core.api.Assertions.assertThat;

import io.papertrail.support.DecisionCoverage;
import java.util.Map;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Phase 0 check 4: rule coverage of decision tables can be measured. */
class RiskDecisionTest {

    @RegisterExtension
    static DecisionCoverage risk = DecisionCoverage.of("checks/risk-check.dmn");

    @ParameterizedTest
    @CsvSource({"250000, true, HIGH", "100001, false, HIGH", "100000, true, MEDIUM", "5000, false, LOW"})
    void riskLevel(double estimatedCost, boolean heritageZone, String expected) {
        var result = risk.evaluate("check-risk", Map.of("estimatedCost", estimatedCost, "heritageZone", heritageZone));

        assertThat(result.getSingleResult().<String>getSingleEntry()).isEqualTo(expected);
    }
}
