package io.papertrail.appeal.adapter.in.workflow;

import io.papertrail.appeal.application.AppealLetters;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Notify applicant of final rejection" in {@code pt-permit-application}. */
@Component("sendFinalRejection")
@ExternalSideEffect
class SendFinalRejection implements JavaDelegate {

    private final AppealLetters letters;

    SendFinalRejection(AppealLetters letters) {
        this.letters = letters;
    }

    @Override
    public void execute(DelegateExecution execution) {
        letters.sendFinalRejection(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
