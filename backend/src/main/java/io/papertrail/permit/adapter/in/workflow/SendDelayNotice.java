package io.papertrail.permit.adapter.in.workflow;

import io.papertrail.permit.application.PermitLetters;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Notify applicant of delay" in {@code pt-permit-application}. */
@Component("sendDelayNotice")
@ExternalSideEffect
class SendDelayNotice implements JavaDelegate {

    private final PermitLetters letters;

    SendDelayNotice(PermitLetters letters) {
        this.letters = letters;
    }

    @Override
    public void execute(DelegateExecution execution) {
        letters.sendDelayNotice(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
