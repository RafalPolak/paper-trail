package io.papertrail.workflow.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.papertrail.workflow.WorkItem;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.RuntimeService;
import org.operaton.bpm.engine.TaskService;
import org.operaton.bpm.engine.runtime.VariableInstanceQuery;
import org.operaton.bpm.engine.task.Task;
import org.operaton.bpm.engine.task.TaskQuery;

/** What happens between two queries. {@code EnquiryIT} and others cover the rest with a real engine. */
class EngineTaskInboxTest {

    private final TaskService tasks = mock();
    private final BusinessKeys businessKeys = mock();
    private final RuntimeService runtime = mock();
    private final EngineTaskInbox inbox = new EngineTaskInbox(tasks, runtime, businessKeys, mock());

    @Test
    void aTaskWhoseProcessHasJustEndedIsGone() {
        var open = task("task-1", "instance-1");
        var gone = task("task-2", "instance-2");
        TaskQuery query = mock(RETURNS_SELF);
        doReturn(List.of(open, gone)).when(query).listPage(0, 20);
        when(tasks.createTaskQuery()).thenReturn(query);
        VariableInstanceQuery topics = mock(RETURNS_SELF);
        doReturn(List.of()).when(topics).list();
        when(runtime.createVariableInstanceQuery()).thenReturn(topics);
        when(businessKeys.of(any())).thenReturn(Map.of("instance-1", "case-1"));

        assertThat(inbox.findClaimedBy("carol", 0, 20).items()).extracting(WorkItem::id).containsExactly("task-1");
    }

    private static Task task(String id, String processInstanceId) {
        Task task = mock();
        when(task.getId()).thenReturn(id);
        when(task.getProcessInstanceId()).thenReturn(processInstanceId);
        when(task.getExecutionId()).thenReturn("execution-of-" + id);
        when(task.getCreateTime()).thenReturn(new Date());
        return task;
    }
}
