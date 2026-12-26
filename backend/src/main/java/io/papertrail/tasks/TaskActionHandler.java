package io.papertrail.tasks;

import io.papertrail.api.generated.model.TaskContext;
import io.papertrail.api.generated.model.TaskSubmission;
import io.papertrail.identity.CurrentUser;
import io.papertrail.workflow.WorkItem;
import java.util.Map;
import java.util.Set;

/**
 * Connects one kind of user task to the module that owns the case. The handler decides which process
 * variables the engine gets, so users can never set them directly (ADR-007).
 */
public interface TaskActionHandler<S extends TaskSubmission> {

    /** Form key of the user task in the BPMN file. */
    String formKey();

    Class<S> submissionType();

    /** ID of the case a task is about. That is the case of its process, unless the process works on many cases. */
    default String caseOf(WorkItem item) {
        return item.businessKey();
    }

    /** One-line descriptions for the inbox, by case. Called once per page, so use a single query. */
    Map<String, TaskSubject> describe(Set<String> caseIds);

    /** Everything a person needs to see to do the task. */
    TaskContext context(WorkItem item);

    /**
     * Applies the user's decision to the case. Runs in the same transaction as completing the task.
     *
     * @return variables that decide how the process continues
     */
    Map<String, Object> complete(WorkItem item, S submission, CurrentUser user);
}
