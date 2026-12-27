package io.papertrail.applicant.adapter.in.workflow;

import io.papertrail.applicant.application.ApplicantDesk;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/**
 * The step "Check details automatically" in {@code pt-applicant-verification}. The model decides what the score
 * means.
 */
@Component("preCheckApplicant")
class PreCheckApplicant implements JavaDelegate {

    private final ApplicantDesk desk;

    PreCheckApplicant(ApplicantDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        var result = desk.preCheck(UUID.fromString(execution.getProcessBusinessKey()));
        execution.setVariable("riskScore", result.riskScore());
        execution.setVariable("duplicateSuspected", result.duplicateSuspected());
    }
}
