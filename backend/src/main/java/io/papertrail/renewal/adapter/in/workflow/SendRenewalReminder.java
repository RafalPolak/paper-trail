package io.papertrail.renewal.adapter.in.workflow;

import io.papertrail.renewal.application.RenewalDesk;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.BpmnError;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** An address that doesn't work is part of the business, so the diagram shows what happens next. */
@Component("sendRenewalReminder")
@ExternalSideEffect
class SendRenewalReminder implements JavaDelegate {

    private final RenewalDesk desk;

    SendRenewalReminder(RenewalDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        var delivered = desk.remind(
                UUID.fromString((String) execution.getVariable("permitId")),
                UUID.fromString(execution.getProcessBusinessKey()));
        if (!delivered) {
            throw new BpmnError("REMINDER_UNDELIVERABLE");
        }
    }
}
