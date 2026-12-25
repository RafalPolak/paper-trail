package io.papertrail.inspection;

import static org.assertj.core.api.Assertions.assertThat;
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
import io.papertrail.support.RecordedMilestones;
import java.time.Duration;
import java.util.Date;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.operaton.bpm.engine.impl.util.ClockUtil;
import org.operaton.bpm.engine.runtime.ProcessInstance;
import org.operaton.bpm.engine.test.Deployment;

/** P4. Every path through {@code processes/bpmn/p4-site-inspection.bpmn}, with the real decision table. */
@Deployment(resources = {"bpmn/p4-site-inspection.bpmn", "dmn/inspector-assignment.dmn"})
class SiteInspectionProcessTest {

    private static final String CASE = "application-1";
    private static final Duration AFTER_EVERY_DEADLINE = Duration.ofDays(2);

    @RegisterExtension
    static final ProcessTestEngine engine = ProcessTestEngine.withCoverageGate();

    private final JavaDelegate announceVisit = engine.mockDelegate("announceVisit");
    private final JavaDelegate notifyFireDepartment = engine.mockDelegate("notifyFireDepartment");
    private final JavaDelegate requestRepairs = engine.mockDelegate("requestRepairs");
    private final RecordedMilestones milestones = new RecordedMilestones();

    @BeforeEach
    void provideBeans() {
        engine.provideBean("sla", new FixedSla());
        engine.provideBean("milestones", milestones);
    }

    @Test
    void aSiteInOrderPassesTheFirstVisit() throws Exception {
        var inspection = start("NORTH", "HIGH");
        assertThat(task(inspection)).hasCandidateGroup("inspectors-north").hasDueDate(FixedSla.DUE).isNotAssigned();
        assertThat(task(inspection).getPriority()).isEqualTo(75);

        schedule(inspection);
        execute(job("Task_AnnounceVisit", inspection));
        verify(announceVisit).execute(any());
        assertThat(inspection).isWaitingAt("Event_VisitTime");
        engine.passTime(Duration.ofHours(2), "Event_VisitTime");

        assertThat(task(inspection)).hasDefinitionKey("Task_RecordFindings").isAssignedTo("ivan");
        assertThat(task(inspection).getPriority()).isEqualTo(75);
        record(inspection, "PASS", false, false);

        assertThat(inspection).isEnded().hasPassed("Event_InspectionPassed").hasNotPassed("Task_StructuralReview");
        assertThat(milestones.all()).containsExactly("AWAITING_INSPECTION");
    }

    @Test
    void aSiteThatIsNotAcceptableFails() {
        var inspection = visited();

        record(inspection, "FAIL", false, false);

        assertThat(inspection).isEnded().hasPassed("Event_InspectionFailed");
    }

    @Test
    void aSupervisorFindsAnotherTeamWhenNobodySchedules() {
        var inspection = start("NORTH", "LOW");

        engine.passTime(AFTER_EVERY_DEADLINE, "Event_ScheduleDeadline");
        assertThat(task(inspection)).hasDefinitionKey("Task_ReassignInspection").hasCandidateGroup("supervisors");
        complete(task(inspection), Map.of("inspectorGroup", "inspectors-south"));

        assertThat(task(inspection)).hasDefinitionKey("Task_ScheduleVisit").hasCandidateGroup("inspectors-south");
        assertThat(milestones.all()).as("still the same status").containsExactly("AWAITING_INSPECTION");
    }

    @Test
    void aSlowTeamIsReportedAndCanStillSchedule() {
        var inspection = start("SOUTH", "MEDIUM");

        engine.passTime(AFTER_EVERY_DEADLINE, "Event_ScheduleLate");

        assertThat(inspection)
                .hasPassed("Event_ReportDelay", "Event_DelayReported")
                .isWaitingAt("Task_ScheduleVisit");
    }

    @Test
    void anEngineerAndTheFireDepartmentAreBothInvolved() throws Exception {
        var inspection = visited();

        record(inspection, "FAIL", true, true);
        assertThat(inspection).isWaitingAt("Task_StructuralReview", "Task_NotifyFireDepartment");
        execute(job("Task_NotifyFireDepartment", inspection));
        verify(notifyFireDepartment).execute(any());
        assertThat(inspection).as("waits for the engineer").isWaitingAt("Task_StructuralReview");
        assertThat(task("Task_StructuralReview", inspection)).hasCandidateGroup("engineers");
        complete(task("Task_StructuralReview", inspection), Map.of("outcome", "FAIL"));

        assertThat(inspection).isEnded().hasPassed("Event_InspectionFailed");
    }

    @Test
    void anEngineerCanOverruleTheInspector() throws Exception {
        var inspection = visited();
        record(inspection, "PASS", true, false);
        assertThat(inspection).isWaitingAt("Task_StructuralReview").isNotWaitingAt("Task_NotifyFireDepartment");

        complete(task(inspection), Map.of("outcome", "FAIL"));

        assertThat(inspection).isEnded().hasPassed("Event_InspectionFailed");
        verify(notifyFireDepartment, never()).execute(any());
    }

    @Test
    void aHazardWaitsUntilTheFireDepartmentKnows() {
        var inspection = visited();

        record(inspection, "FAIL", false, true);

        assertThat(inspection).isWaitingAt("Task_NotifyFireDepartment").isNotEnded();
        execute(job("Task_NotifyFireDepartment", inspection));
        assertThat(inspection).isEnded();
    }

    @Test
    void afterRepairsAnInspectorComesAgain() throws Exception {
        var inspection = visited();
        record(inspection, "REMEDIABLE", false, false);
        execute(job("Task_RequestRepairs", inspection));
        verify(requestRepairs).execute(any());

        reportRepairs();

        assertThat(inspection).isWaitingAt("Task_ScheduleVisit");
        schedule(inspection);
        engine.passTime(Duration.ofHours(2), "Event_VisitTime");
        record(inspection, "PASS", false, false);
        assertThat(inspection).isEnded().hasPassed("Event_InspectionPassed");
        assertThat(milestones.all())
                .containsExactly("AWAITING_INSPECTION", "AWAITING_REMEDIATION", "AWAITING_INSPECTION");
    }

    /** Emails run next to the process. A broken mail server must not hold up the case. */
    @Test
    void unsentEmailsDoNotStopTheCase() throws Exception {
        var inspection = visited();
        record(inspection, "REMEDIABLE", false, false);
        reportRepairs();
        schedule(inspection);
        engine.passTime(Duration.ofHours(2), "Event_VisitTime");
        record(inspection, "PASS", false, false);

        assertThat(inspection).isEnded();
        verify(announceVisit, never()).execute(any());
        verify(requestRepairs, never()).execute(any());
    }

    @Test
    void withoutRepairsTheInspectionEnds() {
        var inspection = visited();
        record(inspection, "REMEDIABLE", false, false);

        engine.passTime(AFTER_EVERY_DEADLINE, "Event_RepairsOverdue");

        assertThat(inspection).isEnded().hasPassed("Event_NotRepaired");
    }

    private static ProcessInstance start(String region, String riskLevel) {
        return runtimeService().startProcessInstanceByKey(
                "pt-site-inspection", CASE, Map.of("region", region, "riskLevel", riskLevel));
    }

    private static ProcessInstance visited() {
        var inspection = start("NORTH", "MEDIUM");
        schedule(inspection);
        engine.passTime(Duration.ofHours(2), "Event_VisitTime");
        return inspection;
    }

    private static void schedule(ProcessInstance inspection) {
        var inAnHour = Date.from(ClockUtil.getCurrentTime().toInstant().plus(Duration.ofHours(1)));
        complete(task("Task_ScheduleVisit", inspection), Map.of("visitAt", inAnHour, "inspector", "ivan"));
    }

    private static void record(
            ProcessInstance inspection, String outcome, boolean structuralConcern, boolean safetyHazard) {
        complete(
                task("Task_RecordFindings", inspection),
                Map.of("outcome", outcome, "structuralConcern", structuralConcern, "safetyHazard", safetyHazard));
    }

    private static void reportRepairs() {
        runtimeService().createMessageCorrelation("RemediationCompleted").processInstanceBusinessKey(CASE).correlate();
    }
}
