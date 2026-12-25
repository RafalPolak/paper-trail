package io.papertrail.appeal.adapter.in.workflow;

import io.papertrail.appeal.application.AppealDesk;
import io.papertrail.appeal.domain.Outcome;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** Keeps the outcome with the appeal, whoever found it: clerk, panel or chair. */
@Component("recordAppealOutcome")
class RecordAppealOutcome implements JavaDelegate {

    private final AppealDesk desk;

    RecordAppealOutcome(AppealDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        desk.conclude(
                UUID.fromString(execution.getProcessBusinessKey()),
                Outcome.valueOf((String) execution.getVariable("appealOutcome")));
    }
}
