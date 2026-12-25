package io.papertrail.permit.adapter.in.workflow;

import io.papertrail.permit.application.PermitDesk;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

@Component("sendDelayNotice")
@ExternalSideEffect
class SendDelayNotice implements JavaDelegate {

    private final PermitDesk desk;

    SendDelayNotice(PermitDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        desk.sendDelayNotice(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
