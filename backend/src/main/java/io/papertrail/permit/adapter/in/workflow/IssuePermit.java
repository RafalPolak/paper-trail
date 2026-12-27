package io.papertrail.permit.adapter.in.workflow;

import io.papertrail.permit.application.PermitDesk;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Issue permit" in {@code pt-permit-application}. */
@Component("issuePermit")
class IssuePermit implements JavaDelegate {

    private final PermitDesk desk;

    IssuePermit(PermitDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        desk.issuePermit(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
