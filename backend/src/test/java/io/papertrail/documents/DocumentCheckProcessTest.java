package io.papertrail.documents;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.assertThat;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.complete;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.execute;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.job;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.runtimeService;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.task;

import io.papertrail.support.FixedSla;
import io.papertrail.support.ProcessTestEngine;
import io.papertrail.support.RecordedMilestones;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.operaton.bpm.engine.runtime.ProcessInstance;
import org.operaton.bpm.engine.test.Deployment;

/** P3. Every path through {@code processes/bpmn/p3-document-check.bpmn}. */
@Deployment(resources = "bpmn/p3-document-check.bpmn")
class DocumentCheckProcessTest {

    private static final String CASE = "application-1";
    private static final Duration AFTER_THE_DEADLINE = Duration.ofDays(2);

    @RegisterExtension
    static final ProcessTestEngine engine = ProcessTestEngine.withCoverageGate();

    private final JavaDelegate screenDocuments = engine.mockDelegate("screenDocuments");
    private final JavaDelegate sendDocumentRequest = engine.mockDelegate("sendDocumentRequest");
    private final JavaDelegate remindOfDocumentCheck = engine.mockDelegate("remindOfDocumentCheck");
    private final RecordedMilestones milestones = new RecordedMilestones();

    @BeforeEach
    void provideBeans() {
        engine.provideBean("sla", new FixedSla());
        engine.provideBean("milestones", milestones);
    }

    @Test
    void completeDocumentsPassAtOnce() throws Exception {
        var check = start();
        assertThat(task(check)).hasCandidateGroup("clerks").hasDueDate(FixedSla.DUE).isNotAssigned();
        verify(screenDocuments).execute(any());

        accept(check);

        assertThat(check).isEnded().hasPassed("Event_DocumentsComplete");
        assertThat(milestones.all()).containsExactly("IN_DOCUMENT_CHECK");
    }

    @Test
    void theApplicantSendsWhatWasMissing() throws Exception {
        var check = start();
        askAgain(check);
        execute(job("Task_RequestDocuments", check));
        verify(sendDocumentRequest).execute(any());

        resubmit();

        assertThat(check).isWaitingAt("Task_VerifyDocuments");
        verify(screenDocuments, times(2)).execute(any());
        accept(check);
        assertThat(check).isEnded().hasPassed("Event_DocumentsComplete");
        assertThat(milestones.all()).containsExactly("IN_DOCUMENT_CHECK", "AWAITING_DOCUMENTS", "IN_DOCUMENT_CHECK");
    }

    /** The email and the waiting run side by side. A broken mail server must not hold up the case. */
    @Test
    void anUnsentEmailDoesNotStopTheCase() throws Exception {
        var check = start();
        askAgain(check);

        resubmit();
        accept(check);

        assertThat(check).isEnded();
        verify(sendDocumentRequest, never()).execute(any());
    }

    @Test
    void nothingArrivesBeforeTheDeadline() {
        var check = start();
        askAgain(check);
        execute(job("Task_RequestDocuments", check));

        engine.passTime(AFTER_THE_DEADLINE, "Event_DeadlinePassed");

        assertThat(check).isEnded().hasPassed("Event_NothingSent");
    }

    @Test
    void afterTheLastTryTheCheckGivesUp() {
        var check = start();

        complete(task(check), Map.of("documentsComplete", false, "tryLeft", false));

        assertThat(check).isEnded().hasPassed("Event_NoTryLeft").hasNotPassed("Event_AwaitingDocuments");
    }

    @Test
    void clerksAreRemindedAndTheTaskStaysOpen() throws Exception {
        var check = start();

        engine.passTime(AFTER_THE_DEADLINE, "Event_CheckOverdue");
        execute(job("Task_RemindClerks", check));

        verify(remindOfDocumentCheck).execute(any());
        assertThat(check).hasPassed("Event_ClerksReminded").isWaitingAt("Task_VerifyDocuments");
    }

    private static ProcessInstance start() {
        return runtimeService().startProcessInstanceByKey("pt-document-check", CASE);
    }

    private static void accept(ProcessInstance check) {
        complete(task(check), Map.of("documentsComplete", true, "tryLeft", false));
    }

    private static void askAgain(ProcessInstance check) {
        complete(task(check), Map.of("documentsComplete", false, "tryLeft", true));
        assertThat(check).isWaitingAt("Gateway_DocumentsOrDeadline", "Task_RequestDocuments");
    }

    private static void resubmit() {
        runtimeService().createMessageCorrelation("DocumentsResubmitted").processInstanceBusinessKey(CASE).correlate();
    }
}
