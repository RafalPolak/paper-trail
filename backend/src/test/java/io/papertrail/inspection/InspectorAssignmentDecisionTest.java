package io.papertrail.inspection;

import static org.assertj.core.api.Assertions.assertThat;

import io.papertrail.support.DecisionCoverage;
import java.util.Map;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Every rule of {@code processes/dmn/inspector-assignment.dmn}. */
class InspectorAssignmentDecisionTest {

    @RegisterExtension
    static DecisionCoverage assignment = DecisionCoverage.of("dmn/inspector-assignment.dmn");

    @ParameterizedTest
    @CsvSource({
        "NORTH, LOW,    inspectors-north, 25",
        "NORTH, MEDIUM, inspectors-north, 50",
        "NORTH, HIGH,   inspectors-north, 75",
        "SOUTH, LOW,    inspectors-south, 25",
        "SOUTH, MEDIUM, inspectors-south, 50",
        "SOUTH, HIGH,   inspectors-south, 75"
    })
    void teamAndPriority(String region, String riskLevel, String inspectorGroup, int priority) {
        var result = assignment.evaluate("inspector-assignment", Map.of("region", region, "riskLevel", riskLevel))
                .getSingleResult();

        assertThat(result.getEntryMap())
                .containsEntry("inspectorGroup", inspectorGroup)
                .containsEntry("priority", priority);
    }
}
