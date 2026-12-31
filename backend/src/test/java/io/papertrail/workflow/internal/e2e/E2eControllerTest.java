package io.papertrail.workflow.internal.e2e;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.operaton.bpm.engine.ManagementService;
import org.operaton.bpm.engine.OptimisticLockingException;
import org.operaton.bpm.engine.ProcessEngineException;
import org.operaton.bpm.engine.RuntimeService;
import org.operaton.bpm.engine.runtime.Job;
import org.operaton.bpm.engine.runtime.ProcessInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** The shortcuts for end-to-end tests. */
@WebMvcTest(E2eController.class)
@ActiveProfiles("e2e")
@EnableResilientMethods
class E2eControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean(answers = RETURNS_DEEP_STUBS)
    RuntimeService runtime;

    @MockitoBean(answers = RETURNS_DEEP_STUBS)
    ManagementService management;

    @BeforeEach
    void twoCasesWaitForAVisit() {
        ProcessInstance instance = mock();
        when(instance.getId()).thenReturn("instance-1");
        when(runtime.createProcessInstanceQuery().processInstanceBusinessKey("case-1").list())
                .thenReturn(List.of(instance));
        var otherTimer = timer("job-2", "instance-2");
        var timer = timer("job-1", "instance-1");
        when(management.createJobQuery().timers().activityId("Event_VisitTime").list())
                .thenReturn(List.of(otherTimer, timer));
    }

    static Stream<ProcessEngineException> conflicts() {
        return Stream.of(
                new OptimisticLockingException("the email was sent"),
                new ProcessEngineException("ENGINE-03077 Cannot resolve parent with id '1' of execution '2'"));
    }

    @ParameterizedTest
    @MethodSource("conflicts")
    void triesAgainWhenAnotherStepWasFaster(ProcessEngineException conflict) throws Exception {
        doThrow(conflict).doNothing().when(management).executeJob("job-1");

        mvc.perform(post("/e2e/cases/case-1/timers/Event_VisitTime")).andExpect(status().isNoContent());

        verify(management, times(2)).executeJob("job-1");
    }

    @Test
    void triesOnlyOnceWhenTheStepItselfFails() {
        var problem = new ProcessEngineException("ENGINE-16004 Unknown property used in expression");
        doThrow(problem).when(management).executeJob("job-1");

        assertThatThrownBy(() -> mvc.perform(post("/e2e/cases/case-1/timers/Event_VisitTime")))
                .hasRootCause(problem);

        verify(management).executeJob("job-1");
    }

    @Test
    void firesTheTimerOfThisCaseOnly() throws Exception {
        mvc.perform(post("/e2e/cases/case-1/timers/Event_VisitTime")).andExpect(status().isNoContent());

        verify(management).executeJob("job-1");
        verify(management, never()).executeJob("job-2");
    }

    @Test
    void usesUpAllAttemptsOfAFailingStep() throws Exception {
        var step = timer("job-3", "instance-1");
        // Asked before every attempt, and once more in the end
        when(step.getRetries()).thenReturn(2, 1, 0);
        when(management.createJobQuery().messages().list()).thenReturn(List.of(step));
        doThrow(new IllegalStateException("mail server down")).when(management).executeJob("job-3");

        mvc.perform(post("/e2e/cases/case-1/attempts")).andExpect(status().isNoContent());

        verify(management, times(2)).executeJob("job-3");
    }

    private static Job timer(String id, String processInstanceId) {
        Job job = mock();
        when(job.getId()).thenReturn(id);
        when(job.getProcessInstanceId()).thenReturn(processInstanceId);
        return job;
    }
}
