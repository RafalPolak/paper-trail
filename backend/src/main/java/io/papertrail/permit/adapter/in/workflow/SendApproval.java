package io.papertrail.permit.adapter.in.workflow;

import io.papertrail.permit.application.PermitLetters;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Send permit to applicant" in {@code pt-permit-application}. */
@Component("sendApproval")
@ExternalSideEffect
class SendApproval implements JavaDelegate {

    private final PermitLetters letters;

    SendApproval(PermitLetters letters) {
        this.letters = letters;
    }

    @Override
    public void execute(DelegateExecution execution) {
        letters.sendApproval(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
