package io.papertrail.tasks.internal;

import io.papertrail.api.generated.TasksApi;
import io.papertrail.api.generated.model.TaskClaim;
import io.papertrail.api.generated.model.TaskDetails;
import io.papertrail.api.generated.model.TaskPage;
import io.papertrail.api.generated.model.TaskScope;
import io.papertrail.api.generated.model.TaskSubmission;
import io.papertrail.api.generated.model.TaskSummary;
import io.papertrail.identity.CurrentUser;
import io.papertrail.identity.SignedInUser;
import io.papertrail.tasks.internal.TaskDesk.DescribedTask;
import io.papertrail.workflow.WorkItem;
import java.time.ZoneOffset;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/** The inbox and the work on single tasks, the same for all processes. Checks nothing itself, see {@link TaskDesk}. */
@RestController
class TaskController implements TasksApi {

    private final TaskDesk desk;
    private final SignedInUser signedInUser;

    TaskController(TaskDesk desk, SignedInUser signedInUser) {
        this.desk = desk;
        this.signedInUser = signedInUser;
    }

    @Override
    public ResponseEntity<TaskPage> listTasks(TaskScope scope, Integer page, Integer size) {
        var user = signedInUser.get();
        var found = desk.list(scope, page, size, user);
        return ResponseEntity.ok(new TaskPage(
                found.tasks().stream().map(task -> summary(task, user)).toList(), found.total()));
    }

    @Override
    public ResponseEntity<TaskDetails> getTask(String taskId) {
        var user = signedInUser.get();
        var opened = desk.open(taskId, user);
        return ResponseEntity.ok(
                new TaskDetails(summary(opened.task(), user), opened.context(), opened.releasable()));
    }

    @Override
    public ResponseEntity<Void> claimTask(String taskId) {
        desk.claim(taskId, signedInUser.get());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> releaseTask(String taskId) {
        desk.release(taskId, signedInUser.get());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> completeTask(String taskId, TaskSubmission submission) {
        desk.complete(taskId, submission, signedInUser.get());
        return ResponseEntity.noContent().build();
    }

    private static TaskClaim claim(WorkItem item, CurrentUser user) {
        if (item.assignee().isEmpty()) {
            return TaskClaim.OPEN;
        }
        return item.isAssignedTo(user.username()) ? TaskClaim.MINE : TaskClaim.COLLEAGUE;
    }

    private static TaskSummary summary(DescribedTask task, CurrentUser user) {
        var item = task.item();
        var summary = new TaskSummary(
                item.id(),
                item.name(),
                item.formKey(),
                task.subject().reference(),
                task.subject().title(),
                item.createdAt().atOffset(ZoneOffset.UTC),
                claim(item, user),
                item.isUrgent());
        item.dueAt().ifPresent(dueAt -> summary.setDueAt(dueAt.atOffset(ZoneOffset.UTC)));
        return summary;
    }
}
