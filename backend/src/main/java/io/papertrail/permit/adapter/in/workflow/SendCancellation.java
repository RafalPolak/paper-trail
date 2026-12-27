package io.papertrail.permit.adapter.in.workflow;

import io.papertrail.permit.application.PermitLetters;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Notify applicant of cancellation" in {@code pt-permit-application}. */
@Component("sendCancellation")
@ExternalSideEffect
class SendCancellation implements JavaDelegate {

    private final PermitLetters letters;

    SendCancellation(PermitLetters letters) {
        this.letters = letters;
    }

    @Override
    public void execute(DelegateExecution execution) {
        letters.sendCancellation(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
