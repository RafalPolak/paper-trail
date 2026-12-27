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
import org.operaton.bpm.model.bpmn.instance.FlowElement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Reads the incidents of the engine. Only failed background steps count, because nothing else can be repeated. */
@Component
class EngineIncidents implements Incidents {

    private static final Logger LOG = LoggerFactory.getLogger(EngineIncidents.class);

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
        var open = failedSteps();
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
                        nameOf(incident),
                        Optional.ofNullable(keys.get(incident.getProcessInstanceId())),
                        Optional.ofNullable(incident.getIncidentMessage()).orElse("No error message"),
                        incident.getIncidentTimestamp().toInstant()))
                .toList();
    }

    @Override
    public long countOpen() {
        return failedSteps().size();
    }

    /**
     * If a step fails in a process that another one called, the engine reports it for both. Only the first
     * report has a job that can run again.
     */
    private List<org.operaton.bpm.engine.runtime.Incident> failedSteps() {
        return failedJobs().orderByIncidentTimestamp().desc().list().stream()
                .filter(incident -> incident.getId().equals(incident.getRootCauseIncidentId()))
                .toList();
    }

    /** Without a name in the diagram, the ID has to do. An administrator needs the rest of the list in any case. */
    private String nameOf(org.operaton.bpm.engine.runtime.Incident incident) {
        // A step that runs several times has a technical suffix, which isn't in the diagram.
        var stepId = incident.getActivityId().split("#")[0];
        FlowElement step = repository
                .getBpmnModelInstance(incident.getProcessDefinitionId())
                .getModelElementById(stepId);
        return Optional.ofNullable(step).map(FlowElement::getName).orElse(stepId);
    }

    @Override
    public void retry(String incidentId, String username) {
        var incident = Optional.ofNullable(failedJobs().incidentId(incidentId).singleResult())
                .orElseThrow(() -> ProblemException.notFound(
                        "INCIDENT_NOT_FOUND", "This problem doesn't exist any more. Someone may have solved it."));
        LOG.info(
                "{} runs the stuck step {} again, process instance {}",
                username,
                incident.getActivityId(),
                incident.getProcessInstanceId());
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
