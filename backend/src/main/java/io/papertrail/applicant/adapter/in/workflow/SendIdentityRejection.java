package io.papertrail.applicant.adapter.in.workflow;

import io.papertrail.applicant.application.ApplicantDesk;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Notify applicant of rejection" in {@code pt-applicant-verification}. */
@Component("sendIdentityRejection")
@ExternalSideEffect
class SendIdentityRejection implements JavaDelegate {

    private final ApplicantDesk desk;

    SendIdentityRejection(ApplicantDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        desk.sendRejection(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
