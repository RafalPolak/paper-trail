package io.papertrail.permit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.assertThat;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.execute;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.job;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.runtimeService;

import io.papertrail.support.ProcessTestEngine;
import io.papertrail.support.RecordedMilestones;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.operaton.bpm.engine.runtime.ProcessInstance;
import org.operaton.bpm.engine.test.Deployment;

/** P5, first version. Every path through {@code processes/bpmn/p5-permit-application.bpmn}. */
@Deployment(resources = "bpmn/p5-permit-application.bpmn")
class PermitApplicationProcessTest {

    @RegisterExtension
    static final ProcessTestEngine engine = ProcessTestEngine.withCoverageGateAndStubs("pt-document-check");

    private final JavaDelegate sendIncompleteRejection = engine.mockDelegate("sendIncompleteRejection");
    private final RecordedMilestones milestones = new RecordedMilestones();

    @BeforeEach
    void provideBeans() {
        engine.provideBean("milestones", milestones);
    }

    @Test
    void theReviewStartsOnceTheDocumentsAreComplete() throws Exception {
        var application = submit();
        assertThat(application)
                .calledProcessInstance("pt-document-check")
                .hasBusinessKey("application-1");

        engine.finishStub("pt-document-check");

        assertThat(application).isEnded().hasPassed("Event_ReadyForReview");
        assertThat(milestones.all()).containsExactly("IN_REVIEW");
        verify(sendIncompleteRejection, never()).execute(any());
    }

    @Test
    void withoutDocumentsTheApplicationIsRejected() throws Exception {
        var application = submit();

        engine.failStub("pt-document-check", "DOCS_INCOMPLETE");

        assertThat(milestones.all()).containsExactly("REJECTED_INCOMPLETE");
        assertThat(application).isWaitingAt("Task_NotifyIncomplete");
        execute(job(application));
        assertThat(application).isEnded().hasPassed("Event_ApplicationRejected");
        verify(sendIncompleteRejection).execute(any());
    }

    private static ProcessInstance submit() {
        return runtimeService().createMessageCorrelation("PermitApplicationSubmitted")
                .processInstanceBusinessKey("application-1")
                .correlateStartMessage();
    }
}
