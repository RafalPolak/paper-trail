package io.papertrail.tasks.internal;

import io.papertrail.api.generated.model.TaskContext;
import io.papertrail.api.generated.model.TaskSubmission;
import io.papertrail.identity.CurrentUser;
import io.papertrail.shared.ProblemException;
import io.papertrail.tasks.TaskActionHandler;
import io.papertrail.tasks.TaskSubject;
import io.papertrail.workflow.WorkItem;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Finds the handler for a task by its form key. */
@Component
public class TaskActions {

    private final Map<String, TaskActionHandler<?>> handlers;

    TaskActions(List<TaskActionHandler<?>> handlers) {
        this.handlers = handlers.stream()
                .collect(Collectors.toUnmodifiableMap(TaskActionHandler::formKey, Function.identity()));
    }

    public Set<String> formKeys() {
        return handlers.keySet();
    }

    String caseOf(WorkItem item) {
        return handler(item.formKey()).caseOf(item);
    }

    Map<String, TaskSubject> describe(String formKey, Set<String> caseIds) {
        return handler(formKey).describe(caseIds);
    }

    TaskContext context(WorkItem item) {
        return handler(item.formKey()).context(item);
    }

    Map<String, Object> complete(WorkItem item, TaskSubmission submission, CurrentUser user) {
        return complete(handler(item.formKey()), item, submission, user);
    }

    private static <S extends TaskSubmission> Map<String, Object> complete(
            TaskActionHandler<S> handler, WorkItem item, TaskSubmission submission, CurrentUser user) {
        if (!handler.submissionType().isInstance(submission)) {
            throw ProblemException.conflict("WRONG_FORM", "This task needs a different form. Reload the page.");
        }
        return handler.complete(item, handler.submissionType().cast(submission), user);
    }

    private TaskActionHandler<?> handler(String formKey) {
        return Optional.<TaskActionHandler<?>>ofNullable(handlers.get(formKey))
                .orElseThrow(() -> new IllegalStateException("No handler for form key " + formKey));
    }
}
