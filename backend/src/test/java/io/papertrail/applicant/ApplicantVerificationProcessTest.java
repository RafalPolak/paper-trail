package io.papertrail.applicant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.assertThat;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.complete;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.execute;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.job;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.runtimeService;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.task;

import io.papertrail.support.FixedSla;
import io.papertrail.support.ProcessTestEngine;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.operaton.bpm.engine.runtime.ProcessInstance;
import org.operaton.bpm.engine.test.Deployment;

/** P2. Every path through {@code processes/bpmn/p2-applicant-verification.bpmn}. */
@Deployment(resources = "bpmn/p2-applicant-verification.bpmn")
class ApplicantVerificationProcessTest {

    @RegisterExtension
    static final ProcessTestEngine engine = ProcessTestEngine.withCoverageGate();

    private final JavaDelegate preCheckApplicant = engine.mockDelegate("preCheckApplicant");
    private final JavaDelegate activateApplicant = engine.mockDelegate("activateApplicant");
    private final JavaDelegate sendIdentityRejection = engine.mockDelegate("sendIdentityRejection");

    @BeforeEach
    void provideDeadlines() {
        engine.provideBean("sla", new FixedSla());
    }

    @Test
    void withoutDoubtsTheApplicantIsVerifiedAtOnce() throws Exception {
        var verification = start(29, false);

        assertThat(verification).isEnded().hasPassed("Event_ApplicantVerified").hasNotPassed("Task_VerifyIdentity");
        verify(activateApplicant).execute(any());
    }

    @ParameterizedTest
    @CsvSource({"30, false", "0, true"})
    void doubtsGoToAClerk(int riskScore, boolean duplicateSuspected) throws Exception {
        var verification = start(riskScore, duplicateSuspected);

        assertThat(verification).isWaitingAt("Task_VerifyIdentity");
        assertThat(task(verification)).hasCandidateGroup("clerks").hasDueDate(FixedSla.DUE).isNotAssigned();
        verify(activateApplicant, never()).execute(any());
    }

    @Test
    void aClerkConfirmsTheIdentity() throws Exception {
        var verification = start(30, false);

        complete(task(verification), Map.of("identityVerified", true));

        assertThat(verification).isEnded().hasPassed("Event_ApplicantVerified");
        verify(activateApplicant).execute(any());
        verify(sendIdentityRejection, never()).execute(any());
    }

    @Test
    void aClerkRejectsAndTheApplicantIsToldInTheBackground() throws Exception {
        var verification = start(30, false);

        complete(task(verification), Map.of("identityVerified", false));

        assertThat(verification).isWaitingAt("Task_NotifyRejection");
        verify(sendIdentityRejection, never()).execute(any());

        execute(job(verification));

        assertThat(verification).isEnded().hasPassed("Event_ApplicantRejected");
        verify(sendIdentityRejection).execute(any());
        verify(activateApplicant, never()).execute(any());
    }

    private ProcessInstance start(int riskScore, boolean duplicateSuspected) throws Exception {
        doAnswer(call -> {
                    DelegateExecution execution = call.getArgument(0);
                    execution.setVariable("riskScore", riskScore);
                    execution.setVariable("duplicateSuspected", duplicateSuspected);
                    return null;
                })
                .when(preCheckApplicant).execute(any());
        return runtimeService().startProcessInstanceByKey("pt-applicant-verification", "profile-1");
    }
}
