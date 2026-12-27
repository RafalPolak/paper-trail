package io.papertrail.workflow.internal;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toSet;

import io.papertrail.workflow.ProcessMonitor;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.operaton.bpm.engine.HistoryService;
import org.operaton.bpm.engine.ManagementService;
import org.operaton.bpm.engine.RuntimeService;
import org.operaton.bpm.engine.management.ProcessDefinitionStatistics;
import org.operaton.bpm.engine.repository.ProcessDefinition;
import org.operaton.bpm.engine.runtime.Incident;
import org.springframework.stereotype.Component;

/** Counts and lists running process instances. */
@Component
class EngineProcessMonitor implements ProcessMonitor {

    private final ManagementService management;
    private final HistoryService history;
    private final RuntimeService runtime;

    EngineProcessMonitor(ManagementService management, HistoryService history, RuntimeService runtime) {
        this.management = management;
        this.history = history;
        this.runtime = runtime;
    }

    @Override
    public List<Summary> summarize() {
        // Cases keep the version of the process they started with, so one process can have several.
        return management.createProcessDefinitionStatisticsQuery().includeFailedJobs().list().stream()
                .collect(groupingBy(ProcessDefinition::getKey))
                .values()
                .stream()
                .map(EngineProcessMonitor::toSummary)
                .sorted(Comparator.comparing(Summary::name))
                .toList();
    }

    private static Summary toSummary(List<ProcessDefinitionStatistics> versions) {
        var newest = versions.stream()
                .max(Comparator.comparingInt(ProcessDefinition::getVersion))
                .orElseThrow();
        return new Summary(
                newest.getKey(),
                newest.getName(),
                versions.stream().mapToLong(ProcessDefinitionStatistics::getInstances).sum(),
                versions.stream().mapToLong(ProcessDefinitionStatistics::getFailedJobs).sum());
    }

    @Override
    public Page findRunning(String processKey, int page, int size) {
        var query = history.createHistoricProcessInstanceQuery()
                .processDefinitionKey(processKey)
                .unfinished();
        var stuck = runtime.createIncidentQuery().processDefinitionKeyIn(processKey).list().stream()
                .map(Incident::getProcessInstanceId)
                .collect(toSet());
        var items = query.orderByProcessInstanceStartTime().desc().listPage(page * size, size).stream()
                .map(instance -> new Instance(
                        Optional.ofNullable(instance.getBusinessKey()),
                        instance.getStartTime().toInstant(),
                        stuck.contains(instance.getId())))
                .toList();
        return new Page(items, query.count());
    }
}
