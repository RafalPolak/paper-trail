package io.papertrail.checks;

import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.runtimeService;

import io.papertrail.support.DecisionCoverage;
import io.papertrail.support.ProcessTestEngine;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.operaton.bpm.engine.test.Deployment;

/** Tests that pass but cover too little. {@link CoverageGateTest} runs them and expects the gates to fail. */
final class CoverageGateFixture {

    private CoverageGateFixture() {}

    @Deployment(resources = {"checks/withdrawal-check.bpmn", "checks/child-check.bpmn"})
    static class OnlyStartsTheProcess {

        @RegisterExtension
        static final ProcessTestEngine engine =
                ProcessTestEngine.withCoverageGate("target/process-test-coverage-fixtures");

        @Test
        void starts() {
            runtimeService().createMessageCorrelation("ApplicationSubmitted")
                    .processInstanceBusinessKey("application-1")
                    .correlateStartMessage();
        }
    }

    static class UsesOneRule {

        @RegisterExtension
        static DecisionCoverage risk = DecisionCoverage.of("checks/risk-check.dmn");

        @Test
        void highRisk() {
            risk.evaluate("check-risk", Map.of("estimatedCost", 250_000.0, "heritageZone", false));
        }
    }
}
