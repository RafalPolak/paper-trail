package io.papertrail.enquiry.adapter.in.workflow;

import io.papertrail.enquiry.application.EnquiryDesk;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Send answer" in {@code pt-enquiry}. */
@Component("sendEnquiryAnswer")
@ExternalSideEffect
class SendEnquiryAnswer implements JavaDelegate {

    private final EnquiryDesk desk;

    SendEnquiryAnswer(EnquiryDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        desk.sendAnswer(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
