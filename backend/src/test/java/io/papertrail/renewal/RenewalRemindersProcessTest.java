package io.papertrail.renewal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.assertThat;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.complete;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.execute;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.job;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.managementService;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.runtimeService;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.taskService;

import io.papertrail.support.FixedSla;
import io.papertrail.support.ProcessTestEngine;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.operaton.bpm.engine.delegate.BpmnError;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.operaton.bpm.engine.runtime.ProcessInstance;
import org.operaton.bpm.engine.task.Task;
import org.operaton.bpm.engine.test.Deployment;

/** P7. Every path through {@code processes/bpmn/p7-permit-renewal-reminders.bpmn}. */
@Deployment(resources = "bpmn/p7-permit-renewal-reminders.bpmn")
class RenewalRemindersProcessTest {

    private static final String PROCESS = "pt-permit-renewal-reminders";

    @RegisterExtension
    static final ProcessTestEngine engine = ProcessTestEngine.withCoverageGate();

    private final JavaDelegate recordSummary = engine.mockDelegate("recordRenewalSummary");
    private final List<String> reminded = new ArrayList<>();

    @BeforeEach
    void provideBeans() {
        engine.provideBean("sla", new FixedSla());
        engine.provideBean("sendRenewalReminder", (JavaDelegate) execution -> {
            var permit = (String) execution.getVariable("permitId");
            if (permit.startsWith("gone")) {
                throw new BpmnError("REMINDER_UNDELIVERABLE");
            }
            reminded.add(permit);
        });
        engine.provideBean("noteUnreachableHolder", (JavaDelegate) execution -> {
            @SuppressWarnings("unchecked")
            var unreachable = new ArrayList<>((Collection<String>) execution.getVariable("unreachable"));
            unreachable.add((String) execution.getVariable("permitId"));
            execution.setVariable("unreachable", unreachable);
        });
    }

    @Test
    void withoutExpiringPermitsThereIsNothingToDo() throws Exception {
        expiring();

        var scan = request();

        assertThat(scan).isEnded().hasPassed("Event_NothingToDo").hasNotPassed("Task_RemindHolder");
        verify(recordSummary, never()).execute(any());
    }

    @Test
    void holdersAreRemindedOneAfterTheOther() throws Exception {
        expiring("permit-1", "permit-2", "permit-3");

        var scan = request();
        for (int sent = 0; sent < 3; sent++) {
            assertThat(reminded).hasSize(sent);
            execute(job(scan));
        }

        assertThat(reminded).containsExactly("permit-1", "permit-2", "permit-3");
        assertThat(scan).isEnded().hasPassed("Event_ScanFinished").hasNotPassed("Event_AddressUnknown");
        verify(recordSummary).execute(any());
    }

    /** One bad address must not keep the others waiting until a clerk has time. */
    @Test
    void clerksContactUnreachableHoldersAfterAllEmailsAreSent() throws Exception {
        expiring("gone-1", "permit-2", "gone-3");
        var scan = request();

        execute(job(scan));
        assertThat(contacts()).as("while emails are still being sent").isEmpty();
        execute(job(scan));
        execute(job(scan));

        assertThat(reminded).containsExactly("permit-2");
        assertThat(scan).isWaitingAt("Task_ContactHolder");
        assertThat(contacts().stream().map(task -> taskService().getVariable(task.getId(), "topic")))
                .containsExactlyInAnyOrder("gone-1", "gone-3");
        for (var contact : contacts()) {
            assertThat(contact).hasCandidateGroup("clerks");
            verify(recordSummary, never()).execute(any());
            complete(contact);
        }
        assertThat(scan).isEnded();
        verify(recordSummary).execute(any());
    }

    @Test
    void theTimerStartsAScanEveryMorning() {
        expiring("permit-1");
        var timer = managementService().createJobQuery().timers().activityId("Event_EveryMorning").singleResult();
        assertThat(LocalTime.ofInstant(timer.getDuedate().toInstant(), ZoneId.systemDefault())).isEqualTo("05:00");

        managementService().executeJob(timer.getId());

        var scan = runtimeService().createProcessInstanceQuery().processDefinitionKey(PROCESS).singleResult();
        assertThat(scan).hasPassed("Event_EveryMorning", "Task_FindExpiringPermits");
        execute(job(scan));
        assertThat(reminded).containsExactly("permit-1");
        assertThat(managementService().createJobQuery().timers().activityId("Event_EveryMorning").count())
                .as("tomorrow's timer")
                .isOne();
    }

    private void expiring(String... permits) {
        engine.provideBean("findExpiringPermits", (JavaDelegate) execution -> execution.setVariables(Map.of(
                "permits", new ArrayList<>(List.of(permits)), "unreachable", new ArrayList<String>())));
    }

    private static ProcessInstance request() {
        return runtimeService().createMessageCorrelation("RenewalScanRequested")
                .processInstanceBusinessKey("scan-1")
                .correlateStartMessage();
    }

    private static List<Task> contacts() {
        return taskService().createTaskQuery().taskDefinitionKey("Task_ContactHolder").list();
    }
}
