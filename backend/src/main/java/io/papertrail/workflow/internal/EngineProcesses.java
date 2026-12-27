package io.papertrail.workflow.internal;

import io.papertrail.shared.ProblemException;
import io.papertrail.workflow.ProcessMessage;
import io.papertrail.workflow.ProcessSignal;
import io.papertrail.workflow.Processes;
import java.util.Map;
import org.operaton.bpm.engine.MismatchingMessageCorrelationException;
import org.operaton.bpm.engine.RuntimeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Starts processes and delivers messages, always in the name of the person who caused it. */
@Component
class EngineProcesses implements Processes {

    private static final Logger LOG = LoggerFactory.getLogger(EngineProcesses.class);

    private final RuntimeService runtime;
    private final EngineUser engineUser;

    EngineProcesses(RuntimeService runtime, EngineUser engineUser) {
        this.runtime = runtime;
        this.engineUser = engineUser;
    }

    @Override
    public void start(String processKey, String businessKey, String username) {
        LOG.info("Starting process {} for case {}", processKey, businessKey);
        engineUser.run(username, () -> runtime.startProcessInstanceByKey(processKey, businessKey));
    }

    @Override
    public void startByMessage(
            ProcessMessage message, String businessKey, String username, Map<String, Object> variables) {
        LOG.info("Starting the process that waits for {} for case {}", message.nameInModel(), businessKey);
        engineUser.run(username, () -> runtime.createMessageCorrelation(message.nameInModel())
                .processInstanceBusinessKey(businessKey)
                .setVariables(variables)
                .correlateStartMessage());
    }

    @Override
    public void deliver(ProcessMessage message, String businessKey, String username) {
        LOG.info("Telling the process of case {}: {}", businessKey, message.nameInModel());
        try {
            engineUser.run(username, () -> runtime.createMessageCorrelation(message.nameInModel())
                    .processInstanceBusinessKey(businessKey)
                    .correlate());
        } catch (MismatchingMessageCorrelationException nothingWaits) {
            // The status of the case allowed it, so a deadline or a colleague was faster just now.
            LOG.info("No process of case {} waits for {} any more", businessKey, message.nameInModel());
            throw ProblemException.conflict("TOO_LATE", "This isn't possible any more. Reload the page to see why.");
        }
    }

    @Override
    public void broadcast(ProcessSignal signal, String username, Map<String, Object> variables) {
        LOG.info("Telling every process that listens: {}", signal.nameInModel());
        engineUser.run(username, () -> runtime.createSignalEvent(signal.nameInModel())
                .setVariables(variables)
                .send());
    }
}
