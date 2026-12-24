package io.papertrail.workflow.internal;

import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;

import io.papertrail.shared.ProblemException;
import io.papertrail.workflow.Incidents;
import java.util.List;
import java.util.Optional;
import org.operaton.bpm.engine.ManagementService;
import org.operaton.bpm.engine.RepositoryService;
import org.operaton.bpm.engine.RuntimeService;
import org.operaton.bpm.engine.impl.util.ClockUtil;
import org.operaton.bpm.engine.repository.ProcessDefinition;
import org.operaton.bpm.engine.runtime.IncidentQuery;
import org.springframework.stereotype.Component;

@Component
class EngineIncidents implements Incidents {

    private static final int RETRIES = 3;

    private final RuntimeService runtime;
    private final RepositoryService repository;
    private final ManagementService management;
    private final BusinessKeys businessKeys;
    private final EngineUser engineUser;

    EngineIncidents(
            RuntimeService runtime,
            RepositoryService repository,
            ManagementService management,
            BusinessKeys businessKeys,
            EngineUser engineUser) {
        this.runtime = runtime;
        this.repository = repository;
        this.management = management;
        this.businessKeys = businessKeys;
        this.engineUser = engineUser;
    }

    @Override
    public List<Incident> findOpen() {
        var open = failedJobs().orderByIncidentTimestamp().desc().list();
        var keys = businessKeys.of(
                open.stream().map(incident -> incident.getProcessInstanceId()).collect(toSet()));
        var processNames = open.stream()
                .map(incident -> incident.getProcessDefinitionId())
                .distinct()
                .map(repository::getProcessDefinition)
                .collect(toMap(ProcessDefinition::getId, ProcessDefinition::getName));
        return open.stream()
                .map(incident -> new Incident(
                        incident.getId(),
                        processNames.get(incident.getProcessDefinitionId()),
                        incident.getActivityId(),
                        Optional.ofNullable(keys.get(incident.getProcessInstanceId())),
                        Optional.ofNullable(incident.getIncidentMessage()).orElse("No error message"),
                        incident.getIncidentTimestamp().toInstant()))
                .toList();
    }

    @Override
    public void retry(String incidentId, String username) {
        var incident = Optional.ofNullable(failedJobs().incidentId(incidentId).singleResult())
                .orElseThrow(() -> ProblemException.notFound(
                        "INCIDENT_NOT_FOUND", "This problem doesn't exist any more. Someone may have solved it."));
        var now = ClockUtil.getCurrentTime();
        engineUser.run(username, () -> management
                .setJobRetries(RETRIES)
                .jobId(incident.getConfiguration())
                .dueDate(now)
                .execute());
    }

    private IncidentQuery failedJobs() {
        return runtime.createIncidentQuery().incidentType("failedJob");
    }
}
