package io.papertrail.checks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.testkit.engine.EngineTestKit;
import org.junit.platform.testkit.engine.Events;

/** A gate that can't fail is worthless, so this proves that both model coverage gates do. */
class CoverageGateTest {

    @Test
    void lowProcessCoverageFailsTheTestClass() {
        assertThat(failuresOf(CoverageGateFixture.OnlyStartsTheProcess.class))
                .singleElement().asString().containsIgnoringCase("coverage");
    }

    @Test
    void lowDecisionCoverageFailsTheTestClass() {
        assertThat(failuresOf(CoverageGateFixture.UsesOneRule.class))
                .singleElement().asString().contains("rules never matched: [Rule_Heritage, Rule_Other]");
    }

    private static List<String> failuresOf(Class<?> testClass) {
        var results = EngineTestKit.engine("junit-jupiter").selectors(selectClass(testClass)).execute();
        assertThat(messagesOf(results.testEvents())).as("the tests themselves pass").isEmpty();
        return messagesOf(results.containerEvents());
    }

    private static List<String> messagesOf(Events events) {
        return events.failed().stream()
                .map(event -> event.getRequiredPayload(TestExecutionResult.class))
                .map(result -> String.valueOf(result.getThrowable().orElseThrow()))
                .toList();
    }
}
