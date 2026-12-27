package io.papertrail.inspection.adapter.in.workflow;

import io.papertrail.inspection.application.InspectionDesk;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Notify fire department" in {@code pt-site-inspection}. The inspection waits for it. */
@Component("notifyFireDepartment")
@ExternalSideEffect
class NotifyFireDepartment implements JavaDelegate {

    private final InspectionDesk desk;

    NotifyFireDepartment(InspectionDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        desk.notifyFireDepartment(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
