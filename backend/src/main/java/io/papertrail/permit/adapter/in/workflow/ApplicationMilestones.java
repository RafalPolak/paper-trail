package io.papertrail.permit.adapter.in.workflow;

import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.application.PermitDesk;
import io.papertrail.workflow.MilestoneReached;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Keeps the status of an application in step with its process and the processes it calls. */
@Component
class ApplicationMilestones {

    private final PermitDesk desk;

    ApplicationMilestones(PermitDesk desk) {
        this.desk = desk;
    }

    @EventListener
    void on(MilestoneReached event) {
        desk.reach(UUID.fromString(event.businessKey()), ApplicationStatus.valueOf(event.milestone()));
    }
}
