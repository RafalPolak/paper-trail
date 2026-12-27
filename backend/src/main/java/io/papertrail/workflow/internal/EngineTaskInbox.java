package io.papertrail.workflow.internal;

import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;

import io.papertrail.shared.ProblemException;
import io.papertrail.workflow.TaskInbox;
import io.papertrail.workflow.WorkItem;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.operaton.bpm.engine.RuntimeService;
import org.operaton.bpm.engine.TaskAlreadyClaimedException;
import org.operaton.bpm.engine.TaskService;
import org.operaton.bpm.engine.runtime.VariableInstance;
import org.operaton.bpm.engine.task.IdentityLink;
import org.operaton.bpm.engine.task.Task;
import org.operaton.bpm.engine.task.TaskQuery;
import org.springframework.stereotype.Component;

/** Reads tasks from the engine and turns them into {@link WorkItem}s, with as few queries as possible (ADR-006). */
@Component
class EngineTaskInbox implements TaskInbox {

    /** Input parameter of user tasks, see {@link WorkItem#topic()}. */
    private static final String TOPIC = "topic";

    private final TaskService tasks;
    private final RuntimeService runtime;
    private final BusinessKeys businessKeys;
    private final EngineUser engineUser;

    EngineTaskInbox(TaskService tasks, RuntimeService runtime, BusinessKeys businessKeys, EngineUser engineUser) {
        this.tasks = tasks;
        this.runtime = runtime;
        this.businessKeys = businessKeys;
        this.engineUser = engineUser;
    }

    @Override
    public Page findClaimedBy(String username, int page, int size) {
        return find(tasks.createTaskQuery().taskAssignee(username), page, size);
    }

    @Override
    public Page findUnclaimed(Set<String> groups, int page, int size) {
        if (groups.isEmpty()) {
            return new Page(List.of(), 0);
        }
        return find(tasks.createTaskQuery().taskCandidateGroupIn(List.copyOf(groups)).taskUnassigned(), page, size);
    }

    private Page find(TaskQuery query, int page, int size) {
        var sorted = query.initializeFormKeys().orderByDueDate().asc().orderByTaskPriority().desc();
        return new Page(toWorkItems(sorted.listPage(page * size, size)), query.count());
    }

    @Override
    public Optional<WorkItem> find(String taskId) {
        return toWorkItems(tasks.createTaskQuery().taskId(taskId).initializeFormKeys().list()).stream().findFirst();
    }

    private List<WorkItem> toWorkItems(List<Task> found) {
        var keys = businessKeys.of(found.stream().map(Task::getProcessInstanceId).collect(toSet()));
        var topics = topicsOf(found);
        return found.stream()
                // Without a case, the process has ended since the first query, and the task with it.
                .filter(task -> keys.containsKey(task.getProcessInstanceId()))
                .map(task -> new WorkItem(
                        task.getId(),
                        task.getName(),
                        task.getFormKey(),
                        keys.get(task.getProcessInstanceId()),
                        task.getCreateTime().toInstant(),
                        Optional.ofNullable(task.getDueDate()).map(Date::toInstant),
                        Optional.ofNullable(task.getAssignee()),
                        task.getPriority(),
                        Optional.ofNullable(topics.get(task.getExecutionId()))))
                .toList();
    }

    /** One query, however many tasks. */
    private Map<String, String> topicsOf(List<Task> found) {
        if (found.isEmpty()) {
            return Map.of();
        }
        return runtime.createVariableInstanceQuery()
                .variableName(TOPIC)
                .executionIdIn(found.stream().map(Task::getExecutionId).toArray(String[]::new))
                .list()
                .stream()
                .collect(toMap(VariableInstance::getExecutionId, topic -> (String) topic.getValue()));
    }

    @Override
    public Set<String> candidateGroups(String taskId) {
        return tasks.getIdentityLinksForTask(taskId).stream()
                .map(IdentityLink::getGroupId)
                .filter(Objects::nonNull)
                .collect(toSet());
    }

    @Override
    public void claim(String taskId, String username) {
        try {
            engineUser.run(username, () -> tasks.claim(taskId, username));
        } catch (TaskAlreadyClaimedException alreadyClaimed) {
            throw ProblemException.conflict("TASK_ALREADY_CLAIMED", "A colleague has just taken this task.");
        }
    }

    @Override
    public void release(String taskId, String username) {
        engineUser.run(username, () -> tasks.setAssignee(taskId, null));
    }

    @Override
    public void complete(String taskId, String username, Map<String, Object> variables) {
        engineUser.run(username, () -> tasks.complete(taskId, variables));
    }
}
