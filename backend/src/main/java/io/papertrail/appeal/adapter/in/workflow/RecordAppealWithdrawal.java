package io.papertrail.appeal.adapter.in.workflow;

import io.papertrail.appeal.application.AppealDesk;
import io.papertrail.appeal.domain.Outcome;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The applicant changed their mind. Tells the main process, too. */
@Component("recordAppealWithdrawal")
class RecordAppealWithdrawal implements JavaDelegate {

    private final AppealDesk desk;

    RecordAppealWithdrawal(AppealDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        desk.conclude(UUID.fromString(execution.getProcessBusinessKey()), Outcome.WITHDRAWN);
        execution.setVariable("appealOutcome", Outcome.WITHDRAWN.name());
    }
}
