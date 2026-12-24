package io.papertrail.workflow.internal;

import io.papertrail.workflow.Processes;
import org.operaton.bpm.engine.RuntimeService;
import org.springframework.stereotype.Component;

@Component
class EngineProcesses implements Processes {

    private final RuntimeService runtime;
    private final EngineUser engineUser;

    EngineProcesses(RuntimeService runtime, EngineUser engineUser) {
        this.runtime = runtime;
        this.engineUser = engineUser;
    }

    @Override
    public void start(String processKey, String businessKey, String username) {
        engineUser.run(username, () -> runtime.startProcessInstanceByKey(processKey, businessKey));
    }
}
