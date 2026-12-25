package io.papertrail.permit;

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
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.taskService;

import io.papertrail.support.FixedSla;
import io.papertrail.support.ProcessTestEngine;
import io.papertrail.support.RecordedMilestones;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.operaton.bpm.engine.runtime.ProcessInstance;
import org.operaton.bpm.engine.task.IdentityLink;
import org.operaton.bpm.engine.task.Task;
import org.operaton.bpm.engine.test.Deployment;

/** P5. Every path through {@code processes/bpmn/p5-permit-application.bpmn}. */
@Deployment(resources = {"bpmn/p5-permit-application.bpmn", "dmn/application-classification.dmn"})
class PermitApplicationProcessTest {

    private static final String CASE = "application-1";
    private static final String DOCUMENT_CHECK = "pt-document-check";
    private static final String INSPECTION = "pt-site-inspection";
    private static final String APPEAL = "pt-appeal";
    private static final Duration LATER = Duration.ofDays(2);

    @RegisterExtension
    static final ProcessTestEngine engine =
            ProcessTestEngine.withCoverageGateAndStubs(DOCUMENT_CHECK, INSPECTION, APPEAL);

    private final JavaDelegate recordTerms = engine.mockDelegate("recordTerms");
    private final JavaDelegate sendFeeRequest = engine.mockDelegate("sendFeeRequest");
    private final JavaDelegate sendCancellation = engine.mockDelegate("sendCancellation");
    private final JavaDelegate bookFee = engine.mockDelegate("bookFee");
    private final JavaDelegate refundFee = engine.mockDelegate("refundFee");
    private final JavaDelegate sendWithdrawalConfirmation = engine.mockDelegate("sendWithdrawalConfirmation");
    private final JavaDelegate sendIncompleteRejection = engine.mockDelegate("sendIncompleteRejection");
    private final JavaDelegate sendDelayNotice = engine.mockDelegate("sendDelayNotice");
    private final JavaDelegate issuePermit = engine.mockDelegate("issuePermit");
    private final JavaDelegate sendApproval = engine.mockDelegate("sendApproval");
    private final JavaDelegate sendRejection = engine.mockDelegate("sendRejection");
    private final JavaDelegate sendRemand = engine.mockDelegate("sendRemand");
    private final JavaDelegate sendFinalRejection = engine.mockDelegate("sendFinalRejection");
    private final RecordedMilestones milestones = new RecordedMilestones();

    @BeforeEach
    void provideBeans() {
        engine.provideBean("milestones", milestones);
        engine.provideBean("sla", new FixedSla());
    }

    // ---- The way to a decision

    @Test
    void aSimpleProjectNeedsNoReviewsAndNoInspection() throws Exception {
        var application = submit(renovation());
        verify(recordTerms).execute(any());
        assertThat(application).variables()
                .containsEntry("riskLevel", "LOW")
                .containsEntry("fee", 148L)
                .containsEntry("requiresInspection", false);

        pay();
        verify(bookFee).execute(any());
        assertThat(application).calledProcessInstance(DOCUMENT_CHECK).hasBusinessKey(CASE);
        engine.finishStub(DOCUMENT_CHECK);

        assertThat(application).isWaitingAtExactly("Task_DecideApplication", "Task_RequestFee");
        assertThat(task("Task_DecideApplication", application)).hasCandidateGroup("case-officers");
        decide(application, true, false);

        verify(issuePermit).execute(any());
        execute(job("Task_NotifyApproval", application));
        verify(sendApproval).execute(any());
        assertThat(application).isEnded().hasPassed("Event_PermitIssued").hasNotPassed("Task_SignOff");
        assertThat(milestones.all())
                .containsExactly("AWAITING_PAYMENT", "IN_REVIEW", "AWAITING_DECISION", "APPROVED");
    }

    @Test
    void departmentsAndInspectorsWorkAtTheSameTime() {
        var application = submit(project("RENOVATION", 48_000, false, true));
        pay();
        engine.finishStub(DOCUMENT_CHECK);

        var inspection = assertThat(application).calledProcessInstance(INSPECTION);
        inspection.hasBusinessKey(CASE);
        inspection.variables().containsEntry("region", "NORTH").containsEntry("riskLevel", "MEDIUM");
        assertThat(reviews()).singleElement().satisfies(PermitApplicationProcessTest::isForEnvironment);

        engine.finishStub(INSPECTION);
        assertThat(application).isWaitingAt("Task_DepartmentalReview").isNotWaitingAt("Task_DecideApplication");
        complete(reviews().getFirst());

        assertThat(application).isWaitingAt("Task_DecideApplication");
        assertThat(milestones.all())
                .containsExactly("AWAITING_PAYMENT", "IN_REVIEW", "IN_REVIEW", "AWAITING_DECISION");
    }

    private static void isForEnvironment(Task review) {
        assertThat(review).hasCandidateGroup("dept-environment");
        assertThat(taskService().getVariable(review.getId(), "topic")).isEqualTo("environment");
    }

    @Test
    void everyDepartmentHasToAnswer() {
        var application = submit(project("DEMOLITION", 20_000, true, false));
        pay();
        engine.finishStub(DOCUMENT_CHECK);
        engine.finishStub(INSPECTION);

        assertThat(reviews().stream().map(PermitApplicationProcessTest::groupOf))
                .containsExactlyInAnyOrder("dept-fire", "dept-heritage", "dept-environment");
        reviews().stream().skip(1).forEach(review -> complete(review));
        assertThat(application).isNotWaitingAt("Task_DecideApplication");
        complete(reviews().getFirst());

        assertThat(application).isWaitingAt("Task_DecideApplication");
    }

    // ---- The decision

    @Test
    void aSupervisorSignsWhenItMatters() {
        var application = readyToDecide();

        decide(application, true, true);

        assertThat(application).isWaitingAt("Task_SignOff").hasNotPassed("Task_IssuePermit");
        assertThat(task("Task_SignOff", application)).hasCandidateGroup("supervisors");
        complete(task("Task_SignOff", application), Map.of("approved", true));
        assertThat(application).hasPassed("Task_IssuePermit").isWaitingAt("Task_NotifyApproval");
    }

    @Test
    void withoutTheSignatureTheApplicationIsRejected() throws Exception {
        var application = readyToDecide();
        decide(application, true, true);

        complete(task("Task_SignOff", application), Map.of("approved", false));

        verify(issuePermit, never()).execute(any());
        assertThat(milestones.all()).endsWith("REJECTED").doesNotContain("APPROVED");
    }

    // ---- After a rejection

    @Test
    void aRejectionIsFinalWhenNobodyAppealsInTime() throws Exception {
        var application = readyToDecide();

        decide(application, false, false);
        execute(job("Task_NotifyRejection", application));

        verify(sendRejection).execute(any());
        assertThat(application).hasPassed("Event_RejectionExplained").isWaitingAt("Gateway_AppealOrDeadline");
        engine.passTime(LATER, "Event_AppealWindowClosed");
        execute(job("Task_NotifyFinalRejection", application));
        verify(sendFinalRejection).execute(any());
        assertThat(application).isEnded().hasPassed("Event_FinallyRejected").hasNotPassed("Task_SignOff");
        assertThat(milestones.all()).endsWith("AWAITING_DECISION", "REJECTED", "REJECTED_FINAL");
    }

    @Test
    void anUnsentRejectionDoesNotHoldUpTheAppeal() {
        var application = appealing();

        assertThat(application).calledProcessInstance(APPEAL).hasBusinessKey(CASE);
        assertThat(application).isWaitingAt("Task_NotifyRejection", "Task_Appeal");
    }

    @Test
    void aSuccessfulAppealLeadsToAPermit() throws Exception {
        var application = appealing();

        engine.finishStub(APPEAL, Map.of("appealOutcome", "UPHELD"));

        verify(issuePermit).execute(any());
        assertThat(application).isWaitingAt("Task_NotifyApproval");
        assertThat(milestones.all()).endsWith("REJECTED", "APPROVED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"DISMISSED", "INADMISSIBLE", "WITHDRAWN"})
    void anAppealWithoutSuccessMakesTheRejectionFinal(String outcome) {
        var application = appealing();

        engine.finishStub(APPEAL, Map.of("appealOutcome", outcome));
        execute(job("Task_NotifyFinalRejection", application));

        assertThat(application).isEnded();
        assertThat(milestones.all()).endsWith("REJECTED", "REJECTED_FINAL");
    }

    @Test
    void theSecondDecisionIsFinal() throws Exception {
        var application = appealing();

        engine.finishStub(APPEAL, Map.of("appealOutcome", "REMANDED"));
        execute(job("Task_NotifyRemand", application));
        verify(sendRemand).execute(any());
        assertThat(application).hasPassed("Event_RemandExplained").isWaitingAt("Task_DecideApplication");
        decide(application, false, false);

        assertThat(application).hasPassedInOrder("Event_Rejected", "Event_RejectedForGood");
        assertThat(application).isWaitingAt("Task_NotifyFinalRejection").isNotWaitingAt("Gateway_AppealOrDeadline");
        assertThat(milestones.all())
                .endsWith("REJECTED", "AWAITING_DECISION", "REJECTED", "REJECTED_FINAL");
    }

    @Test
    void theSecondDecisionCanBeAnApproval() {
        var application = appealing();
        engine.finishStub(APPEAL, Map.of("appealOutcome", "REMANDED"));

        decide(application, true, false);
        execute(job("Task_NotifyApproval", application));

        assertThat(application).isEnded().hasPassed("Event_PermitIssued");
    }

    // ---- The fee

    @Test
    void aLateFeeRequestDoesNotHoldUpTheCase() throws Exception {
        var application = submit(renovation());
        pay();

        execute(job("Task_RequestFee", application));

        verify(sendFeeRequest).execute(any());
        assertThat(application).hasPassed("Event_FeeRequested").isWaitingAt("Task_DocumentCheck");
    }

    @Test
    void withoutTheFeeTheApplicationIsCancelled() throws Exception {
        var application = submit(renovation());

        engine.passTime(LATER, "Event_PaymentOverdue");
        execute(job("Task_NotifyCancellation", application));

        verify(sendCancellation).execute(any());
        assertThat(application).isEnded().hasPassed("Event_Cancelled");
        assertThat(milestones.all()).containsExactly("AWAITING_PAYMENT", "CANCELLED_UNPAID");
    }

    // ---- Withdrawal

    @Test
    void withdrawingBeforeThePaymentReturnsNothing() throws Exception {
        var application = submit(renovation());

        correlate("ApplicationWithdrawn");
        execute(job("Event_ReturnFee", application));
        execute(job("Task_ConfirmWithdrawal", application));

        verify(refundFee, never()).execute(any());
        verify(sendWithdrawalConfirmation).execute(any());
        assertThat(application).isEnded().hasPassed("Event_Withdrawn");
        assertThat(milestones.all()).containsExactly("AWAITING_PAYMENT", "WITHDRAWN");
    }

    @Test
    void withdrawingLaterReturnsTheFeeOnceAndStopsEverything() throws Exception {
        var application = submit(project("DEMOLITION", 20_000, true, false));
        pay();
        engine.finishStub(DOCUMENT_CHECK);

        correlate("ApplicationWithdrawn");

        assertThat(reviews()).isEmpty();
        assertThat(runtimeService().createProcessInstanceQuery().count()).as("running processes").isOne();
        // The refund runs in the background, not in the applicant's request.
        verify(refundFee, never()).execute(any());
        execute(job("Event_ReturnFee", application));
        verify(refundFee, times(1)).execute(any());
        execute(job("Task_ConfirmWithdrawal", application));
        assertThat(application).isEnded().hasPassed("Event_Withdrawn");
    }

    // ---- Documents and inspection

    @Test
    void withoutDocumentsTheApplicationIsRejected() throws Exception {
        var application = submit(renovation());
        pay();

        engine.failStub(DOCUMENT_CHECK, "DOCS_INCOMPLETE");
        execute(job("Task_NotifyIncomplete", application));

        assertThat(milestones.all()).containsExactly("AWAITING_PAYMENT", "REJECTED_INCOMPLETE");
        assertThat(application).isEnded().hasPassed("Event_ApplicationIncomplete");
        verify(sendIncompleteRejection).execute(any());
        verify(refundFee, never()).execute(any());
    }

    @Test
    void theApplicantHearsAboutADelayWhileTheInspectionGoesOn() throws Exception {
        var application = inspecting();

        engine.escalateStub(INSPECTION, "INSPECTION_OVERDUE");
        execute(job("Task_NotifyDelay", application));

        verify(sendDelayNotice).execute(any());
        assertThat(application).hasPassed("Event_DelayNotified").isWaitingAt("Task_SiteInspection");
    }

    @Test
    void anUnsentDelayNoticeDoesNotHoldUpTheCase() throws Exception {
        var application = inspecting();
        engine.escalateStub(INSPECTION, "INSPECTION_OVERDUE");

        engine.finishStub(INSPECTION);
        complete(reviews().getFirst());

        assertThat(application).isWaitingAt("Task_DecideApplication").isNotWaitingAt("Task_NotifyDelay");
        verify(sendDelayNotice, never()).execute(any());
    }

    // ---- What supervisors do next to the process

    @Test
    void aSupervisorLooksAtAnOverdueCaseWhileItGoesOn() {
        var application = readyToDecide();

        engine.passTime(LATER, "Event_CaseOverdue");

        assertThat(task("Task_ReviewOverdueCase", application)).hasCandidateGroup("supervisors");
        complete(task("Task_ReviewOverdueCase", application));
        assertThat(application).hasPassed("Event_OverdueReviewed").isWaitingAt("Task_DecideApplication");
    }

    @Test
    void theDecisionClosesAnOpenOverdueReview() {
        var application = readyToDecide();
        engine.passTime(LATER, "Event_CaseOverdue");

        decide(application, true, false);
        execute(job("Task_NotifyApproval", application));

        assertThat(application).isEnded();
    }

    @Test
    void everyMoratoriumIsAssessed() {
        var application = submit(renovation());
        declareMoratorium("moratorium-1");
        execute(job("Task_AssessMoratorium", application));
        declareMoratorium("moratorium-2");
        execute(job("Task_AssessMoratorium", application));

        var assessments = tasks("Task_AssessMoratorium");
        assertThat(assessments.stream().map(open -> taskService().getVariable(open.getId(), "topic")))
                .containsExactlyInAnyOrder("moratorium-1", "moratorium-2");
        assessments.forEach(open -> complete(open));

        assertThat(application).hasPassed("Event_MoratoriumAssessed").isWaitingAt("Task_WaitForFee");
    }

    // ----

    private static ProcessInstance submit(Map<String, Object> project) {
        return runtimeService().createMessageCorrelation("PermitApplicationSubmitted")
                .processInstanceBusinessKey(CASE)
                .setVariables(project)
                .correlateStartMessage();
    }

    private static Map<String, Object> renovation() {
        return project("RENOVATION", 48_000, false, false);
    }

    private static Map<String, Object> project(
            String permitType, long estimatedCost, boolean heritageZone, boolean floodZone) {
        return Map.of(
                "permitType", permitType,
                "estimatedCost", estimatedCost,
                "heritageZone", heritageZone,
                "floodZone", floodZone,
                "region", "NORTH");
    }

    private static void pay() {
        correlate("FeePaid");
    }

    private static void correlate(String message) {
        runtimeService().createMessageCorrelation(message).processInstanceBusinessKey(CASE).correlate();
    }

    private static void declareMoratorium(String id) {
        runtimeService().createSignalEvent("MoratoriumDeclared").setVariables(Map.of("moratoriumId", id)).send();
    }

    private static ProcessInstance readyToDecide() {
        var application = submit(renovation());
        pay();
        engine.finishStub(DOCUMENT_CHECK);
        return application;
    }

    private static ProcessInstance appealing() {
        var application = readyToDecide();
        decide(application, false, false);
        correlate("AppealFiled");
        return application;
    }

    private static ProcessInstance inspecting() {
        var application = submit(project("RENOVATION", 48_000, false, true));
        pay();
        engine.finishStub(DOCUMENT_CHECK);
        return application;
    }

    private static void decide(ProcessInstance application, boolean approved, boolean needsSignature) {
        complete(
                task("Task_DecideApplication", application),
                Map.of("approved", approved, "needsSignature", needsSignature));
    }

    private static List<Task> reviews() {
        return tasks("Task_DepartmentalReview");
    }

    private static List<Task> tasks(String id) {
        return taskService().createTaskQuery().taskDefinitionKey(id).list();
    }

    private static String groupOf(Task task) {
        return taskService().getIdentityLinksForTask(task.getId()).stream()
                .map(IdentityLink::getGroupId)
                .findFirst()
                .orElseThrow();
    }
}
