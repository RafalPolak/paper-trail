package io.papertrail.permit;

import static org.assertj.core.api.Assertions.assertThat;

import io.papertrail.support.DecisionCoverage;
import java.util.Map;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Every rule of the three decisions in {@code processes/dmn/application-classification.dmn}. */
class ApplicationClassificationDecisionTest {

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
        var result = classification.evaluate("risk-level", project(permitType, estimatedCost, heritageZone, floodZone));

        assertThat(result.<String>getSingleEntry()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
        "RENOVATION, 48999, LOW,    148, false",
        "RENOVATION, 999,   LOW,    100, false",
        "EXTENSION,  80000, MEDIUM, 330, true",
        "DEMOLITION, 20000, HIGH,   520, true"
    })
    void riskierProjectsCostMoreAndAreInspected(
            String permitType, long estimatedCost, String riskLevel, long fee, boolean requiresInspection) {
        var terms = classification
                .evaluate("application-terms", project(permitType, estimatedCost, false, false))
                .getSingleResult();

        assertThat(terms.<String>getEntry("riskLevel")).isEqualTo(riskLevel);
        assertThat(terms.<Long>getEntry("fee")).isEqualTo(fee);
        assertThat(terms.<Boolean>getEntry("requiresInspection")).isEqualTo(requiresInspection);
    }

    @ParameterizedTest
    @CsvSource({
        "RENOVATION,   1000,   false, false, ''",
        "NEW_BUILDING, 1000,   false, false, fire",
        // Risky and new at the same time still means only one review by the fire department
        "EXTENSION,    300000, false, false, fire",
        "RENOVATION,   300000, false, false, fire",
        "RENOVATION,   1000,   true,  false, heritage",
        "RENOVATION,   1000,   false, true,  environment",
        // Same for environment
        "DEMOLITION,   1000,   true,  true,  fire heritage environment",
        "DEMOLITION,   1000,   false, false, fire environment"
    })
    void requiredReviews(
            String permitType, long estimatedCost, boolean heritageZone, boolean floodZone, String expected) {
        var result =
                classification.evaluate("required-reviews", project(permitType, estimatedCost, heritageZone, floodZone));

        assertThat(String.join(" ", result.<String>collectEntries("department"))).isEqualTo(expected);
    }

    private static Map<String, Object> project(
            String permitType, long estimatedCost, boolean heritageZone, boolean floodZone) {
        return Map.of(
                "permitType", permitType,
                "estimatedCost", estimatedCost,
                "heritageZone", heritageZone,
                "floodZone", floodZone);
    }
}
