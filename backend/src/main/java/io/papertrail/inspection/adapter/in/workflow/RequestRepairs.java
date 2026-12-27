package io.papertrail.inspection.adapter.in.workflow;

import io.papertrail.inspection.application.InspectionDesk;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Ask applicant for repairs" in {@code pt-site-inspection}. */
@Component("requestRepairs")
@ExternalSideEffect
class RequestRepairs implements JavaDelegate {

    private final InspectionDesk desk;

    RequestRepairs(InspectionDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        desk.requestRepairs(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
