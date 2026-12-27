package io.papertrail.permit.adapter.in.workflow;

import io.papertrail.permit.application.PermitLetters;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Notify applicant of missing documents" in {@code pt-permit-application}. */
@Component("sendIncompleteRejection")
@ExternalSideEffect
class SendIncompleteRejection implements JavaDelegate {

    private final PermitLetters letters;

    SendIncompleteRejection(PermitLetters letters) {
        this.letters = letters;
    }

    @Override
    public void execute(DelegateExecution execution) {
        letters.sendIncompleteRejection(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
