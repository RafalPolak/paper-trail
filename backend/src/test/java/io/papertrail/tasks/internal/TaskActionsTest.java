package io.papertrail.tasks.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.papertrail.api.generated.model.AnswerEnquirySubmission;
import io.papertrail.api.generated.model.TaskSubmission;
import io.papertrail.identity.CurrentUser;
import io.papertrail.tasks.TaskActionHandler;
import io.papertrail.workflow.WorkItem;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Every form finds its handler, and only gets the answers it asked for. */
class TaskActionsTest {

    private static final CurrentUser CAROL =
            new CurrentUser("1", "carol", "Carol", "carol@paper-trail.example", Set.of(), Set.of("clerks"));

    private final TaskActionHandler<AnswerEnquirySubmission> handler = mock();

    @BeforeEach
    void configureHandler() {
        when(handler.formKey()).thenReturn("pt:answer-enquiry");
        when(handler.submissionType()).thenReturn(AnswerEnquirySubmission.class);
    }

    @Test
    void theHandlerDecidesWhichVariablesTheProcessGets() {
        var submission = new AnswerEnquirySubmission();
        var task = task("pt:answer-enquiry");
        when(handler.complete(task, submission, CAROL)).thenReturn(Map.of("answered", true));

        var variables = new TaskActions(List.of(handler)).complete(task, submission, CAROL);

        assertThat(variables).containsExactly(Map.entry("answered", true));
    }

    @Test
    void aSubmissionForAnotherFormIsRefused() {
        TaskSubmission otherForm = mock();
        var actions = new TaskActions(List.of(handler));

        assertThatThrownBy(() -> actions.complete(task("pt:answer-enquiry"), otherForm, CAROL))
                .hasMessageContaining("different form");
    }

    @Test
    void anUnknownFormKeyIsAProgrammingError() {
        var actions = new TaskActions(List.of(handler));

        assertThatThrownBy(() -> actions.context(task("pt:unknown")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("pt:unknown");
    }

    private static WorkItem task(String formKey) {
        return new WorkItem(
                "task-1",
                "Answer enquiry",
                formKey,
                "case-1",
                Instant.EPOCH,
                Optional.empty(),
                Optional.of("carol"),
                50,
                Optional.empty());
    }
}
