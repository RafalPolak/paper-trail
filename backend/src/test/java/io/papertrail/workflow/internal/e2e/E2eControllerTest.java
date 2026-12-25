package io.papertrail.workflow.internal.e2e;

import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.ManagementService;
import org.operaton.bpm.engine.RuntimeService;
import org.operaton.bpm.engine.runtime.Job;
import org.operaton.bpm.engine.runtime.ProcessInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(E2eController.class)
@ActiveProfiles("e2e")
class E2eControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean(answers = RETURNS_DEEP_STUBS)
    RuntimeService runtime;

    @MockitoBean(answers = RETURNS_DEEP_STUBS)
    ManagementService management;

    @Test
    void firesTheTimerOfThisCaseOnly() throws Exception {
        ProcessInstance instance = mock();
        when(instance.getId()).thenReturn("instance-1");
        when(runtime.createProcessInstanceQuery().processInstanceBusinessKey("case-1").list())
                .thenReturn(List.of(instance));
        var otherTimer = timer("job-2", "instance-2");
        var timer = timer("job-1", "instance-1");
        when(management.createJobQuery().timers().activityId("Event_VisitTime").list())
                .thenReturn(List.of(otherTimer, timer));

        mvc.perform(post("/e2e/cases/case-1/timers/Event_VisitTime")).andExpect(status().isNoContent());

        verify(management).executeJob("job-1");
        verify(management, never()).executeJob("job-2");
    }

    private static Job timer(String id, String processInstanceId) {
        Job job = mock();
        when(job.getId()).thenReturn(id);
        when(job.getProcessInstanceId()).thenReturn(processInstanceId);
        return job;
    }
}
