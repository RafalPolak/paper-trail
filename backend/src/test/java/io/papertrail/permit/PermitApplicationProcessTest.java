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
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.operaton.bpm.engine.runtime.ProcessInstance;
import org.operaton.bpm.engine.test.Deployment;

/** P5, second version. Every path through {@code processes/bpmn/p5-permit-application.bpmn}. */
@Deployment(resources = {"bpmn/p5-permit-application.bpmn", "dmn/application-classification.dmn"})
class PermitApplicationProcessTest {

    private static final String DOCUMENT_CHECK = "pt-document-check";
    private static final String INSPECTION = "pt-site-inspection";

    @RegisterExtension
    static final ProcessTestEngine engine =
            ProcessTestEngine.withCoverageGateAndStubs(DOCUMENT_CHECK, INSPECTION);

    private final JavaDelegate sendIncompleteRejection = engine.mockDelegate("sendIncompleteRejection");
    private final JavaDelegate sendDelayNotice = engine.mockDelegate("sendDelayNotice");
    private final RecordedMilestones milestones = new RecordedMilestones();

    @BeforeEach
    void provideBeans() {
        engine.provideBean("milestones", milestones);
    }

    @Test
    void theSiteIsInspectedOnceTheDocumentsAreComplete() {
        var application = submit();
        assertThat(application).calledProcessInstance(DOCUMENT_CHECK).hasBusinessKey("application-1");

        engine.finishStub(DOCUMENT_CHECK);

        var inspection = assertThat(application).calledProcessInstance(INSPECTION);
        inspection.hasBusinessKey("application-1");
        inspection.variables().containsEntry("region", "NORTH").containsEntry("riskLevel", "MEDIUM");
        engine.finishStub(INSPECTION);

        assertThat(application).isEnded().hasPassed("Event_ReadyForDecision");
        assertThat(milestones.all()).containsExactly("IN_REVIEW", "AWAITING_DECISION");
    }

    @Test
    void withoutDocumentsTheApplicationIsRejected() throws Exception {
        var application = submit();

        engine.failStub(DOCUMENT_CHECK, "DOCS_INCOMPLETE");

        assertThat(milestones.all()).containsExactly("REJECTED_INCOMPLETE");
        assertThat(application).isWaitingAt("Task_NotifyIncomplete");
        execute(job(application));
        assertThat(application).isEnded().hasPassed("Event_ApplicationRejected");
        verify(sendIncompleteRejection).execute(any());
    }

    @Test
    void theApplicantHearsAboutADelayWhileTheInspectionGoesOn() throws Exception {
        var application = submit();
        engine.finishStub(DOCUMENT_CHECK);

        engine.escalateStub(INSPECTION, "INSPECTION_OVERDUE");
        execute(job("Task_NotifyDelay", application));

        verify(sendDelayNotice).execute(any());
        assertThat(application).hasPassed("Event_DelayNotified").isWaitingAt("Task_SiteInspection");
    }

    @Test
    void anUnsentDelayNoticeDoesNotHoldUpTheCase() throws Exception {
        var application = submit();
        engine.finishStub(DOCUMENT_CHECK);
        engine.escalateStub(INSPECTION, "INSPECTION_OVERDUE");

        engine.finishStub(INSPECTION);

        assertThat(application).isEnded();
        verify(sendDelayNotice, never()).execute(any());
    }

    private static ProcessInstance submit() {
        return runtimeService().createMessageCorrelation("PermitApplicationSubmitted")
                .processInstanceBusinessKey("application-1")
                .setVariables(Map.of(
                        "permitType", "EXTENSION",
                        "estimatedCost", 80_000L,
                        "heritageZone", false,
                        "floodZone", false,
                        "region", "NORTH"))
                .correlateStartMessage();
    }
}
