package io.papertrail.tasks.internal;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toSet;

import io.papertrail.api.generated.model.TaskContext;
import io.papertrail.api.generated.model.TaskScope;
import io.papertrail.api.generated.model.TaskSubmission;
import io.papertrail.identity.CurrentUser;
import io.papertrail.shared.ProblemException;
import io.papertrail.shared.RetryOnConflict;
import io.papertrail.tasks.TaskSubject;
import io.papertrail.workflow.TaskInbox;
import io.papertrail.workflow.WorkItem;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lets people work on tasks, and checks that they may. A task is visible to its candidate groups and to
 * the person who claimed it. Only that person can finish it. Everyone else gets "not found".
 */
@Service
@Transactional
class TaskDesk {

    private static final Logger LOG = LoggerFactory.getLogger(TaskDesk.class);

    record DescribedTask(WorkItem item, TaskSubject subject) {}

    record OpenedTask(DescribedTask task, TaskContext context, boolean releasable) {}

    record Page(List<DescribedTask> tasks, long total) {}

    private final TaskInbox inbox;
    private final TaskActions actions;

    TaskDesk(TaskInbox inbox, TaskActions actions) {
        this.inbox = inbox;
        this.actions = actions;
    }

    @Transactional(readOnly = true)
    public Page list(TaskScope scope, int page, int size, CurrentUser user) {
        var found =
                switch (scope) {
                    case MINE -> inbox.findClaimedBy(user.username(), page, size);
                    case GROUPS -> inbox.findUnclaimed(user.groups(), page, size);
                };
        return new Page(describe(found.items()), found.total());
    }

    @Transactional(readOnly = true)
    public OpenedTask open(String taskId, CurrentUser user) {
        var item = findVisible(taskId, user);
        return new OpenedTask(describe(List.of(item)).getFirst(), actions.context(item), hasGroup(item));
    }

    public void claim(String taskId, CurrentUser user) {
        var item = findVisible(taskId, user);
        inbox.claim(item.id(), user.username());
        report("claimed", item, user);
    }

    public void release(String taskId, CurrentUser user) {
        var item = findOwn(taskId, user);
        if (!hasGroup(item)) {
            // Without a group, nobody would ever find it again.
            throw ProblemException.conflict("TASK_IS_PERSONAL", "This task is yours alone. You can't give it back.");
        }
        inbox.release(item.id(), user.username());
        report("gave back", item, user);
    }

    private boolean hasGroup(WorkItem item) {
        return !inbox.candidateGroups(item.id()).isEmpty();
    }

    /** The case and the process change together, or not at all (ADR-005). */
    @RetryOnConflict
    public void complete(String taskId, TaskSubmission submission, CurrentUser user) {
        var item = findOwn(taskId, user);
        var variables = actions.complete(item, submission, user);
        inbox.complete(item.id(), user.username(), variables);
        report("completed", item, user);
    }

    /** Without what the user decided. Some of it is secret, such as a vote on an appeal. */
    private static void report(String what, WorkItem item, CurrentUser user) {
        LOG.info("{} {} the task \"{}\" of case {}", user.username(), what, item.name(), item.businessKey());
    }

    private WorkItem findOwn(String taskId, CurrentUser user) {
        var item = findVisible(taskId, user);
        if (!item.isAssignedTo(user.username())) {
            throw ProblemException.forbidden("TASK_NOT_CLAIMED", "Claim this task before you work on it.");
        }
        return item;
    }

    private WorkItem findVisible(String taskId, CurrentUser user) {
        return inbox.find(taskId)
                .filter(item -> isVisible(item, user))
                .orElseThrow(() -> ProblemException.notFound(
                        "TASK_NOT_FOUND", "This task is already done, or it isn't one of yours."));
    }

    private boolean isVisible(WorkItem item, CurrentUser user) {
        return item.isAssignedTo(user.username())
                || !Collections.disjoint(inbox.candidateGroups(item.id()), user.groups());
    }

    private List<DescribedTask> describe(List<WorkItem> items) {
        Map<String, TaskSubject> subjects = new HashMap<>();
        items.stream()
                .collect(groupingBy(WorkItem::formKey, mapping(actions::caseOf, toSet())))
                .forEach((formKey, caseIds) -> subjects.putAll(actions.describe(formKey, caseIds)));
        return items.stream()
                .map(item -> new DescribedTask(item, subjects.get(actions.caseOf(item))))
                .toList();
    }
}
