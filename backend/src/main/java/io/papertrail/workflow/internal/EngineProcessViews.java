package io.papertrail.workflow.internal;

import static java.util.stream.Collectors.toSet;

import io.papertrail.workflow.ProcessViews;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import org.operaton.bpm.engine.HistoryService;
import org.operaton.bpm.engine.RepositoryService;
import org.operaton.bpm.engine.RuntimeService;
import org.operaton.bpm.engine.history.HistoricActivityInstance;
import org.operaton.bpm.engine.history.HistoricProcessInstance;
import org.operaton.bpm.engine.runtime.Incident;
import org.springframework.stereotype.Component;

/** Reads from the engine's history which steps of a case are done, and where it is now (ADR-015). */
@Component
class EngineProcessViews implements ProcessViews {

    private final HistoryService history;
    private final RepositoryService repository;
    private final RuntimeService runtime;

    EngineProcessViews(HistoryService history, RepositoryService repository, RuntimeService runtime) {
        this.history = history;
        this.repository = repository;
        this.runtime = runtime;
    }

    @Override
    public List<ProcessView> of(String businessKey) {
        var latest = new LinkedHashMap<String, HistoricProcessInstance>();
        history.createHistoricProcessInstanceQuery()
                .processInstanceBusinessKey(businessKey)
                .orderByProcessInstanceStartTime()
                .asc()
                .list()
                .forEach(instance -> latest.put(instance.getProcessDefinitionKey(), instance));
        return latest.values().stream().map(this::view).toList();
    }

    private ProcessView view(HistoricProcessInstance instance) {
        var activities = history.createHistoricActivityInstanceQuery()
                .processInstanceId(instance.getId())
                .list();
        var active = steps(activities, activity -> activity.getEndTime() == null);
        // A step in a loop may be completed and active at the same time. Then it counts as active.
        var completed = steps(
                activities,
                activity -> activity.getEndTime() != null
                        && !activity.isCanceled()
                        && !active.contains(activity.getActivityId()));
        var failed = runtime.createIncidentQuery().processInstanceId(instance.getId()).list().stream()
                .map(Incident::getActivityId)
                .collect(toSet());
        return new ProcessView(
                instance.getProcessDefinitionName(),
                instance.getEndTime() != null,
                diagram(instance.getProcessDefinitionId()),
                active,
                completed,
                failed);
    }

    /** Without the technical wrapper around steps that run several times, which isn't in the diagram. */
    private static Set<String> steps(
            List<HistoricActivityInstance> activities, Predicate<HistoricActivityInstance> condition) {
        return activities.stream()
                .filter(condition)
                .map(HistoricActivityInstance::getActivityId)
                .filter(id -> !id.contains("#"))
                .collect(toSet());
    }

    private String diagram(String processDefinitionId) {
        try (var model = repository.getProcessModel(processDefinitionId)) {
            return new String(model.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
