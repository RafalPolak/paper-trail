package io.papertrail.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.operaton.bpm.dmn.engine.DmnDecision;
import org.operaton.bpm.dmn.engine.DmnDecisionResult;
import org.operaton.bpm.dmn.engine.DmnEngine;
import org.operaton.bpm.dmn.engine.delegate.DmnDecisionTableEvaluationEvent;
import org.operaton.bpm.dmn.engine.impl.DefaultDmnEngineConfiguration;
import org.operaton.bpm.model.dmn.Dmn;
import org.operaton.bpm.model.dmn.instance.DecisionTable;
import org.operaton.bpm.model.dmn.instance.Rule;

/**
 * Coverage gate for one DMN file. Evaluates its decisions, remembers which rules matched, and fails
 * the test class if too few of the file's rules were ever used.
 *
 * <p>Register it as a {@code static} field with {@code @RegisterExtension}.
 */
public final class DecisionCoverage implements BeforeAllCallback, AfterAllCallback {

    private final String resource;
    private final double minimum;
    private final Set<String> matchedRules = new LinkedHashSet<>();
    private DmnEngine engine;

    private DecisionCoverage(String resource, double minimum) {
        this.resource = resource;
        this.minimum = minimum;
    }

    /** @param resource classpath location of the DMN file, such as {@code dmn/appeal-outcome.dmn} */
    public static DecisionCoverage of(String resource) {
        return new DecisionCoverage(resource, 0.95);
    }

    public DmnDecisionResult evaluate(String decisionKey, Map<String, Object> inputs) {
        DmnDecision decision = engine.parseDecision(decisionKey, open());
        return engine.evaluateDecision(decision, inputs);
    }

    @Override
    public void beforeAll(ExtensionContext context) {
        var configuration = new DefaultDmnEngineConfiguration();
        configuration.getCustomPostDecisionTableEvaluationListeners().add(this::record);
        engine = configuration.buildEngine();
    }

    @Override
    public void afterAll(ExtensionContext context) {
        var allRules = new TreeSet<String>();
        Dmn.readModelFromStream(open()).getModelElementsByType(DecisionTable.class).stream()
                .flatMap(table -> table.getRules().stream())
                .map(Rule::getId)
                .forEach(allRules::add);
        var unused = new TreeSet<>(allRules);
        unused.removeAll(matchedRules);

        assertThat(allRules).as("rules in %s", resource).isNotEmpty();
        assertThat(1 - (double) unused.size() / allRules.size())
                .as("rule coverage of %s, rules never matched: %s", resource, unused)
                .isGreaterThanOrEqualTo(minimum);
    }

    private void record(DmnDecisionTableEvaluationEvent event) {
        event.getMatchingRules().forEach(rule -> matchedRules.add(rule.getId()));
    }

    private InputStream open() {
        try {
            return Objects.requireNonNull(getClass().getClassLoader().getResource(resource), resource).openStream();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
