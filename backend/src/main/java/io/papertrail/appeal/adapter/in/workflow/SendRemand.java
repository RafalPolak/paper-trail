package io.papertrail.appeal.adapter.in.workflow;

import io.papertrail.appeal.application.AppealLetters;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Tell applicant we decide again" in {@code pt-permit-application}. */
@Component("sendRemand")
@ExternalSideEffect
class SendRemand implements JavaDelegate {

    private final AppealLetters letters;

    SendRemand(AppealLetters letters) {
        this.letters = letters;
    }

    @Override
    public void execute(DelegateExecution execution) {
        letters.sendRemand(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
