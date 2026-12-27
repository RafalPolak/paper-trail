package io.papertrail.permit.adapter.in.workflow;

import io.papertrail.permit.application.PermitLetters;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Confirm withdrawal" in {@code pt-permit-application}. */
@Component("sendWithdrawalConfirmation")
@ExternalSideEffect
class SendWithdrawalConfirmation implements JavaDelegate {

    private final PermitLetters letters;

    SendWithdrawalConfirmation(PermitLetters letters) {
        this.letters = letters;
    }

    @Override
    public void execute(DelegateExecution execution) {
        letters.sendWithdrawalConfirmation(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
