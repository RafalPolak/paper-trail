package io.papertrail.permit.adapter.in.workflow;

import io.papertrail.permit.application.PermitLetters;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Notify applicant of rejection" in {@code pt-permit-application}. It also says how to appeal. */
@Component("sendRejection")
@ExternalSideEffect
class SendRejection implements JavaDelegate {

    private final PermitLetters letters;

    SendRejection(PermitLetters letters) {
        this.letters = letters;
    }

    @Override
    public void execute(DelegateExecution execution) {
        letters.sendRejection(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
