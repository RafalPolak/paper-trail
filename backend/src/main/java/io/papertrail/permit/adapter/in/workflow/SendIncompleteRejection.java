package io.papertrail.permit.adapter.in.workflow;

import io.papertrail.permit.application.PermitDesk;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

@Component("sendIncompleteRejection")
@ExternalSideEffect
class SendIncompleteRejection implements JavaDelegate {

    private final PermitDesk desk;

    SendIncompleteRejection(PermitDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        desk.sendIncompleteRejection(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
