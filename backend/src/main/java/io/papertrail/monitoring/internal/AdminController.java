package io.papertrail.monitoring.internal;

import io.papertrail.api.generated.AdminApi;
import io.papertrail.api.generated.model.Incident;
import io.papertrail.api.generated.model.MonitoredCase;
import io.papertrail.api.generated.model.ProcessInstance;
import io.papertrail.api.generated.model.ProcessInstancePage;
import io.papertrail.api.generated.model.ProcessSummary;
import io.papertrail.identity.SignedInUser;
import io.papertrail.workflow.Incidents;
import io.papertrail.workflow.ProcessMonitor;
import io.papertrail.workflow.ProcessViewMapper;
import io.papertrail.workflow.ProcessViews;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

/** The monitor for administrators (ADR-016). It shows where cases stand, but not what is in them. */
@RestController
@PreAuthorize("hasRole('ADMIN')")
class AdminController implements AdminApi {

    private final ProcessMonitor monitor;
    private final ProcessViews processViews;
    private final Incidents incidents;
    private final CaseDirectory cases;
    private final SignedInUser signedInUser;

    AdminController(
            ProcessMonitor monitor,
            ProcessViews processViews,
            Incidents incidents,
            CaseDirectory cases,
            SignedInUser signedInUser) {
        this.monitor = monitor;
        this.processViews = processViews;
        this.incidents = incidents;
        this.cases = cases;
        this.signedInUser = signedInUser;
    }

    @Override
    public ResponseEntity<List<ProcessSummary>> listProcesses() {
        return ResponseEntity.ok(monitor.summarize().stream()
                .map(process -> new ProcessSummary(
                        process.key(), process.name(), (int) process.running(), (int) process.stuck()))
                .toList());
    }

    @Override
    public ResponseEntity<ProcessInstancePage> listProcessInstances(String processKey, Integer page, Integer size) {
        var found = monitor.findRunning(processKey, page, size);
        var names = cases.namesOf(
                found.items().stream().map(ProcessMonitor.Instance::businessKey).toList());
        var items = found.items().stream()
                .map(instance -> new ProcessInstance(
                                instance.startedAt().atOffset(ZoneOffset.UTC), instance.stuck())
                        .businessKey(instance.businessKey().orElse(null))
                        .caseName(instance.businessKey().map(names::get).orElse(null)))
                .toList();
        return ResponseEntity.ok(new ProcessInstancePage(items, found.total()));
    }

    @Override
    public ResponseEntity<MonitoredCase> getMonitoredCase(String businessKey) {
        var names = cases.namesOf(List.of(Optional.of(businessKey)));
        return ResponseEntity.ok(new MonitoredCase(ProcessViewMapper.toApi(processViews.of(businessKey)))
                .caseName(names.get(businessKey)));
    }

    @Override
    public ResponseEntity<List<Incident>> listIncidents() {
        var open = incidents.findOpen();
        var names = cases.namesOf(open.stream().map(Incidents.Incident::businessKey).toList());
        return ResponseEntity.ok(open.stream()
                .map(incident -> new Incident(
                                incident.id(),
                                incident.processName(),
                                incident.step(),
                                incident.stepName(),
                                incident.message(),
                                incident.occurredAt().atOffset(ZoneOffset.UTC))
                        .businessKey(incident.businessKey().orElse(null))
                        .caseName(incident.businessKey().map(names::get).orElse(null)))
                .toList());
    }

    @Override
    public ResponseEntity<Void> retryIncident(String incidentId) {
        incidents.retry(incidentId, signedInUser.get().username());
        return ResponseEntity.noContent().build();
    }
}
