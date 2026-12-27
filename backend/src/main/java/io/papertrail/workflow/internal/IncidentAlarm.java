package io.papertrail.workflow.internal;

import java.util.Optional;
import java.util.Set;
import org.operaton.bpm.engine.impl.history.event.HistoricIncidentEventEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Raises the alarm in the log when a step has failed too often. The engine only warns about each single failure.
 * This is the line to be woken up by, because the case doesn't move until an administrator helps.
 */
@Component
class IncidentAlarm {

    private static final Logger LOG = LoggerFactory.getLogger(IncidentAlarm.class);

    private final BusinessKeys businessKeys;

    IncidentAlarm(BusinessKeys businessKeys) {
        this.businessKeys = businessKeys;
    }

    @EventListener
    void on(HistoricIncidentEventEntity incident) {
        // The engine reports the same problem again for every calling process, and once more when it is solved.
        if (!incident.isOpen() || !incident.getId().equals(incident.getRootCauseIncidentId())) {
            return;
        }
        LOG.error(
                "Step {} of {} is stuck. Case {}, process instance {}. The engine's own log line says why",
                incident.getActivityId(),
                incident.getProcessDefinitionKey(),
                caseOf(incident.getProcessInstanceId()),
                incident.getProcessInstanceId());
    }

    /** If a timer fails to start a process, there is no process instance yet, and no case. */
    private String caseOf(String processInstanceId) {
        return Optional.ofNullable(processInstanceId)
                .map(id -> businessKeys.of(Set.of(id)).get(id))
                .orElse("unknown");
    }
}
