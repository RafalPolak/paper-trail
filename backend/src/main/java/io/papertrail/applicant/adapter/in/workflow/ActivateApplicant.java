package io.papertrail.applicant.adapter.in.workflow;

import io.papertrail.applicant.application.ApplicantDesk;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Activate applicant" in {@code pt-applicant-verification}. From here on, they can apply for permits. */
@Component("activateApplicant")
class ActivateApplicant implements JavaDelegate {

    private final ApplicantDesk desk;

    ActivateApplicant(ApplicantDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        desk.activate(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
