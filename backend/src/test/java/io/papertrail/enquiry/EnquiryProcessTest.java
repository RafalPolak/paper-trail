package io.papertrail.enquiry;

import static org.mockito.ArgumentMatchers.any;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.operaton.bpm.engine.test.Deployment;

/** P1. Every path through {@code processes/bpmn/p1-enquiry.bpmn}. */
@Deployment(resources = "bpmn/p1-enquiry.bpmn")
class EnquiryProcessTest {

    @RegisterExtension
    static final ProcessTestEngine engine = ProcessTestEngine.withCoverageGate();

    private final JavaDelegate sendEnquiryAnswer = engine.mockDelegate("sendEnquiryAnswer");

    @Test
    void aClerkAnswersAndTheAnswerIsSentInTheBackground() throws Exception {
        engine.provideBean("sla", new FixedSla());

        var enquiry = runtimeService().startProcessInstanceByKey("pt-enquiry", "enquiry-1");

        assertThat(enquiry).isWaitingAt("Task_AnswerEnquiry");
        assertThat(task(enquiry)).hasCandidateGroup("clerks").hasDueDate(FixedSla.DUE).isNotAssigned();

        complete(task(enquiry));

        assertThat(enquiry).isWaitingAt("Task_SendAnswer");
        verify(sendEnquiryAnswer, never()).execute(any());

        execute(job(enquiry));

        assertThat(enquiry).isEnded().hasPassed("Task_SendAnswer", "Event_EnquiryAnswered");
        verify(sendEnquiryAnswer).execute(any());
    }
}
