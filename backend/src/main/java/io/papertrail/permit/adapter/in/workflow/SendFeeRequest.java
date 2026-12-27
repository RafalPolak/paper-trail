package io.papertrail.permit.adapter.in.workflow;

import io.papertrail.permit.application.PermitLetters;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Ask applicant for fee" in {@code pt-permit-application}. */
@Component("sendFeeRequest")
@ExternalSideEffect
class SendFeeRequest implements JavaDelegate {

    private final PermitLetters letters;

    SendFeeRequest(PermitLetters letters) {
        this.letters = letters;
    }

    @Override
    public void execute(DelegateExecution execution) {
        letters.sendFeeRequest(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
