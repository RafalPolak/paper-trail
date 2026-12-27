package io.papertrail.inspection.adapter.in.workflow;

import io.papertrail.inspection.application.InspectionDesk;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Announce visit to applicant" in {@code pt-site-inspection}. */
@Component("announceVisit")
@ExternalSideEffect
class AnnounceVisit implements JavaDelegate {

    private final InspectionDesk desk;

    AnnounceVisit(InspectionDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        desk.announceVisit(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
