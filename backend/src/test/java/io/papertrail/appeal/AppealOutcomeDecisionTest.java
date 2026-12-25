package io.papertrail.appeal;

import static org.assertj.core.api.Assertions.assertThat;

import io.papertrail.support.DecisionCoverage;
import java.util.Map;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Every rule of {@code processes/dmn/appeal-outcome.dmn}. */
class AppealOutcomeDecisionTest {

    @RegisterExtension
    static DecisionCoverage outcome = DecisionCoverage.of("dmn/appeal-outcome.dmn");

    @ParameterizedTest
    @CsvSource({
        "3, 0, UPHELD",
        "2, 1, UPHELD",
        "2, 0, UPHELD",
        "1, 2, DISMISSED",
        "0, 2, DISMISSED",
        // One vote each, or two to send it back
        "1, 1, REMANDED",
        "0, 0, REMANDED",
        "1, 0, REMANDED"
    })
    void twoVotesDecide(int upholdVotes, int dismissVotes, String expected) {
        var result = outcome.evaluate(
                "appeal-outcome", Map.of("upholdVotes", upholdVotes, "dismissVotes", dismissVotes));

        assertThat(result.<String>getSingleEntry()).isEqualTo(expected);
    }
}
