package io.papertrail.workflow;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Background steps that failed too often. The process waits there until someone retries. */
public interface Incidents {

    /**
     * @param step ID of the failed step in the BPMN file
     * @param stepName what the diagram calls it
     */
    record Incident(
            String id,
            String processName,
            String step,
            String stepName,
            Optional<String> businessKey,
            String message,
            Instant occurredAt) {}

    /** Newest first. */
    List<Incident> findOpen();

    long countOpen();

    /** Schedules the failed step again. It runs in the background. */
    void retry(String incidentId, String username);
}
