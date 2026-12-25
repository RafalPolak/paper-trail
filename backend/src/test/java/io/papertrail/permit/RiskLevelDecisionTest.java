package io.papertrail.permit;

import static org.assertj.core.api.Assertions.assertThat;

import io.papertrail.support.DecisionCoverage;
import java.util.Map;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Every rule of {@code processes/dmn/application-classification.dmn}. */
class RiskLevelDecisionTest {

    @RegisterExtension
    static DecisionCoverage classification = DecisionCoverage.of("dmn/application-classification.dmn");

    @ParameterizedTest
    @CsvSource({
        // Expensive projects, and nothing else, reach the limit
        "RENOVATION,   250001, false, false, HIGH",
        "RENOVATION,   250000, false, false, LOW",
        // New buildings are riskier where it floods
        "NEW_BUILDING, 100000, false, true,  HIGH",
        "NEW_BUILDING, 100000, true,  false, MEDIUM",
        "DEMOLITION,   1000,   false, false, HIGH",
        "EXTENSION,    100000, false, true,  MEDIUM",
        // Small projects depend on where they are
        "RENOVATION,   1000,   true,  false, MEDIUM",
        "RENOVATION,   1000,   false, true,  MEDIUM",
        "RENOVATION,   1000,   false, false, LOW"
    })
    void riskLevel(String permitType, long estimatedCost, boolean heritageZone, boolean floodZone, String expected) {
        var result = classification.evaluate("risk-level", Map.of(
                "permitType", permitType,
                "estimatedCost", estimatedCost,
                "heritageZone", heritageZone,
                "floodZone", floodZone));

        assertThat(result.<String>getSingleEntry()).isEqualTo(expected);
    }
}
