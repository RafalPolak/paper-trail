package io.papertrail.workflow.internal;

import io.papertrail.workflow.MilestoneReached;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/** For milestone events in BPMN models: {@code ${milestones.reached(execution, 'IN_REVIEW')}}. */
@Component("milestones")
public class Milestones {

    private final ApplicationEventPublisher events;

    Milestones(ApplicationEventPublisher events) {
        this.events = events;
    }

    public void reached(DelegateExecution execution, String milestone) {
        events.publishEvent(new MilestoneReached(execution.getProcessBusinessKey(), milestone));
    }
}
