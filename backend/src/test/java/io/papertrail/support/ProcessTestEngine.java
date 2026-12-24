package io.papertrail.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.time.Duration;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestInstancePostProcessor;
import org.operaton.bpm.engine.ProcessEngineConfiguration;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.operaton.bpm.engine.impl.cfg.StandaloneInMemProcessEngineConfiguration;
import org.operaton.bpm.engine.impl.context.Context;
import org.operaton.bpm.engine.impl.event.CompensationEventHandler;
import org.operaton.bpm.engine.impl.event.EventHandler;
import org.operaton.bpm.engine.impl.interceptor.CommandContext;
import org.operaton.bpm.engine.impl.persistence.entity.EventSubscriptionEntity;
import org.operaton.bpm.engine.impl.util.ClockUtil;
import org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests;
import org.operaton.community.process_test_coverage.engine.platform7.ProcessCoverageConfigurator;
import org.operaton.community.process_test_coverage.junit5.platform7.ProcessEngineCoverageExtension;

/**
 * In-memory engine for process tests, with the BPMN coverage gate switched on.
 *
 * <p>Register it as a {@code static} field with {@code @RegisterExtension}, and deploy models with
 * {@code @Deployment}. Use one test class per process: coverage is measured per class, so that makes
 * it a gate per process.
 */
public final class ProcessTestEngine
        implements TestInstancePostProcessor, BeforeAllCallback, BeforeEachCallback, AfterEachCallback, AfterAllCallback {

    private static final double MINIMUM_COVERAGE = 0.95;

    private final Map<Object, Object> beans;
    private final ProcessEngineCoverageExtension coverage;

    private ProcessTestEngine(String reportDirectory) {
        beans = new HashMap<>();
        coverage = ProcessEngineCoverageExtension.builder(new Configuration(beans))
                .assertClassCoverageAtLeast(MINIMUM_COVERAGE)
                .reportDirectory(reportDirectory)
                .build();
    }

    public static ProcessTestEngine withCoverageGate() {
        return withCoverageGate("target/process-test-coverage");
    }

    public static ProcessTestEngine withCoverageGate(String reportDirectory) {
        return new ProcessTestEngine(reportDirectory);
    }

    /** Mocks the delegate behind {@code ${name}} for the current test. */
    public JavaDelegate mockDelegate(String name) {
        var delegate = mock(JavaDelegate.class, name);
        beans.put(name, delegate);
        return delegate;
    }

    /** Makes an object available to expressions for the current test. */
    public void provideBean(String name, Object bean) {
        beans.put(name, bean);
    }

    /** Moves the engine clock forward and fires the given timer, which must be due by then. */
    public void passTime(Duration duration, String timerEventId) {
        ClockUtil.setCurrentTime(Date.from(ClockUtil.getCurrentTime().toInstant().plus(duration)));
        var management = coverage.getProcessEngine().getManagementService();
        var timer = management.createJobQuery().timers().executable().activityId(timerEventId).singleResult();
        assertThat(timer).as("timer %s is due after %s", timerEventId, duration).isNotNull();
        management.executeJob(timer.getId());
    }

    @Override
    public void postProcessTestInstance(Object testInstance, ExtensionContext context) {
        coverage.postProcessTestInstance(testInstance, context);
    }

    @Override
    public void beforeAll(ExtensionContext context) {
        coverage.beforeAll(context);
    }

    @Override
    public void beforeEach(ExtensionContext context) {
        coverage.beforeEach(context);
        // Operaton Assert otherwise keeps using the engine of the first test class on this thread.
        BpmnAwareTests.init(coverage.getProcessEngine());
    }

    @Override
    public void afterEach(ExtensionContext context) {
        coverage.afterEach(context);
        ClockUtil.reset();
        beans.clear();
    }

    @Override
    public void afterAll(ExtensionContext context) {
        BpmnAwareTests.reset();
        coverage.afterAll(context);
    }

    private static final class Configuration extends StandaloneInMemProcessEngineConfiguration {

        Configuration(Map<Object, Object> beans) {
            setJdbcUrl("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=1000");
            setBeans(beans);
            setHistory(ProcessEngineConfiguration.HISTORY_FULL);
            setEnforceHistoryTimeToLive(true);
            ProcessCoverageConfigurator.initializeProcessCoverageExtensions(this);
        }

        /**
         * Works around a bug in the coverage library 1.0.0. Its compensation handler rejects null
         * arguments, but the engine always passes some, so any compensation fails with a
         * NullPointerException. The library looks its own handler up outside of engine commands, so it
         * still gets that one. The engine, inside a command, gets one that fills in the nulls.
         */
        @Override
        public EventHandler getEventHandler(String type) {
            var handler = super.getEventHandler(type);
            boolean calledByEngine = Context.hasActiveCommandContext();
            return calledByEngine && handler instanceof CompensationEventHandler
                    ? new NullTolerantHandler(handler)
                    : handler;
        }
    }

    /** The engine never reads these arguments for compensation, so any value will do. */
    private record NullTolerantHandler(EventHandler delegate) implements EventHandler {

        @Override
        public String getEventHandlerType() {
            return delegate.getEventHandlerType();
        }

        @Override
        public void handleEvent(
                EventSubscriptionEntity subscription,
                Object payload,
                Object localPayload,
                Object payloadToTriggeredScope,
                String businessKey,
                CommandContext context) {
            delegate.handleEvent(subscription, Map.of(), Map.of(), Map.of(), "", context);
        }
    }
}
