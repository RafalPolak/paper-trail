package io.papertrail.permit.adapter.in.workflow;

import io.papertrail.permit.RiskLevel;
import io.papertrail.permit.Terms;
import io.papertrail.permit.application.PermitDesk;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** Keeps the result of the decision tables with the application. */
@Component("recordTerms")
class RecordTerms implements JavaDelegate {

    private final PermitDesk desk;

    RecordTerms(PermitDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        var riskLevel = RiskLevel.valueOf((String) execution.getVariable("riskLevel"));
        var fee = ((Number) execution.getVariable("fee")).longValue();
        desk.recordTerms(UUID.fromString(execution.getProcessBusinessKey()), new Terms(riskLevel, fee));
    }
}
