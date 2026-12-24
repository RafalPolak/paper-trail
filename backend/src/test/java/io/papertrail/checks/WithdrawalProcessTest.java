package io.papertrail.checks;

import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.assertThat;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.complete;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.runtimeService;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.task;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.taskService;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import io.papertrail.support.ProcessTestEngine;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.operaton.bpm.engine.runtime.ProcessInstance;
import org.operaton.bpm.engine.test.Deployment;

/**
 * Phase 0 checks 3 and 5: the BPMN coverage gate works, and withdrawing refunds the fee exactly once.
 * The model has the same shape as P5: capture fee, then a subprocess that calls a child process.
 */
@Deployment(resources = {"checks/withdrawal-check.bpmn", "checks/child-check.bpmn"})
class WithdrawalProcessTest {

    private static final String CASE = "application-1";

    @RegisterExtension
    static final ProcessTestEngine engine = ProcessTestEngine.withCoverageGate();

    private final JavaDelegate captureFee = engine.mockDelegate("captureFee");
    private final JavaDelegate refundFee = engine.mockDelegate("refundFee");
    private final JavaDelegate notifyDelay = engine.mockDelegate("notifyDelay");

    @Test
    void withdrawingDuringAssessmentRefundsTheFeeOnceAndCancelsTheChild() throws Exception {
        var application = submitAndPay();
        assertThat(application).calledProcessInstance("check-child").isWaitingAt("Task_Verify");

        correlate("ApplicationWithdrawn");

        assertThat(application).isEnded().hasPassed("Event_ReturnFee", "Task_RefundFee", "Event_Withdrawn");
        verify(refundFee, times(1)).execute(any());
        org.assertj.core.api.Assertions.assertThat(runtimeService().createProcessInstanceQuery().count())
                .as("process instances still running")
                .isZero();
    }

    @Test
    void withdrawingBeforePaymentRefundsNothing() throws Exception {
        var application = submit();

        correlate("ApplicationWithdrawn");

        assertThat(application).isEnded().hasPassed("Event_WithdrawnUnpaid");
        verify(captureFee, never()).execute(any());
        verify(refundFee, never()).execute(any());
    }

    @Test
    void paymentDeadlineCancelsTheApplication() {
        var application = submit();

        engine.passTime(Duration.ofDays(8), "Event_PaymentOverdue");

        assertThat(application).isEnded().hasPassed("Event_Cancelled");
    }

    @Test
    void errorInTheChildReachesTheSubprocessBoundary() throws Exception {
        var application = submitAndPay();

        completeChild(false);

        assertThat(application).isEnded().hasPassed("Event_DocumentsIncomplete", "Event_RejectedIncomplete");
        verify(refundFee, never()).execute(any());
    }

    @Test
    void escalationInTheChildReachesTheParentWithoutInterruptingIt() throws Exception {
        var application = submitAndPay();

        engine.passTime(Duration.ofDays(3), "Event_VerifyOverdue");

        verify(notifyDelay, times(1)).execute(any());
        assertThat(application).hasPassed("Event_ChildOverdue").isWaitingAt("Task_DocumentCheck");
        completeChild(true);
        assertThat(application).isWaitingAt("Task_Decide");
    }

    @Test
    void decidingClosesAnOpenOverdueReview() {
        var application = submitAndPay();
        completeChild(true);
        engine.passTime(Duration.ofDays(61), "Event_CaseOverdue");
        assertThat(application).isWaitingAt("Task_Decide", "Task_ReviewOverdue");

        complete(task("Task_Decide", application));

        assertThat(application).isEnded();
    }

    @Test
    void overdueReviewCanBeCompletedOnItsOwn() {
        var application = submitAndPay();
        completeChild(true);
        engine.passTime(Duration.ofDays(61), "Event_CaseOverdue");

        complete(task("Task_ReviewOverdue", application));

        assertThat(application).hasPassed("Event_Reviewed").isWaitingAt("Task_Decide");
    }

    private static ProcessInstance submit() {
        return runtimeService().createMessageCorrelation("ApplicationSubmitted")
                .processInstanceBusinessKey(CASE)
                .correlateStartMessage();
    }

    private static ProcessInstance submitAndPay() {
        var application = submit();
        correlate("FeePaid");
        return application;
    }

    private static void correlate(String message) {
        runtimeService().createMessageCorrelation(message).processInstanceBusinessKey(CASE).correlate();
    }

    private static void completeChild(boolean documentsComplete) {
        var verify = taskService().createTaskQuery().taskDefinitionKey("Task_Verify").singleResult();
        complete(verify, Map.of("documentsComplete", documentsComplete));
    }
}
