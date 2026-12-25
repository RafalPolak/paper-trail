package io.papertrail.appeal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.assertThat;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.complete;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.runtimeService;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.task;
import static org.operaton.bpm.engine.test.assertions.bpmn.BpmnAwareTests.taskService;

import io.papertrail.support.FixedSla;
import io.papertrail.support.ProcessTestEngine;
import io.papertrail.support.RecordedMilestones;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.operaton.bpm.engine.runtime.ProcessInstance;
import org.operaton.bpm.engine.task.Task;
import org.operaton.bpm.engine.test.Deployment;

/** P6. Every path through {@code processes/bpmn/p6-appeal.bpmn}. */
@Deployment(resources = {"bpmn/p6-appeal.bpmn", "dmn/appeal-outcome.dmn"})
class AppealProcessTest {

    @RegisterExtension
    static final ProcessTestEngine engine = ProcessTestEngine.withCoverageGate();

    private final JavaDelegate recordOutcome = engine.mockDelegate("recordAppealOutcome");
    private final RecordedMilestones milestones = new RecordedMilestones();

    @BeforeEach
    void provideBeans() {
        engine.provideBean("milestones", milestones);
        engine.provideBean("sla", new FixedSla());
        engine.provideBean("assemblePanel", (JavaDelegate) execution -> execution.setVariables(Map.of(
                "panel", new ArrayList<>(List.of("paula", "peter", "petra")),
                "upholdVotes", 0,
                "dismissVotes", 0,
                "majority", false)));
        engine.provideBean(
                "recordAppealWithdrawal",
                (JavaDelegate) execution -> execution.setVariable("appealOutcome", "WITHDRAWN"));
    }

    @Test
    void anInadmissibleAppealNeedsNoPanel() throws Exception {
        var appeal = start();
        assertThat(milestones.all()).containsExactly("IN_APPEAL");
        assertThat(task("Task_CheckAdmissibility", appeal)).hasCandidateGroup("clerks");

        complete(
                task("Task_CheckAdmissibility", appeal),
                Map.of("admissible", false, "appealOutcome", "INADMISSIBLE"));

        assertThat(appeal).isEnded().hasNotPassed("Task_AssemblePanel").variables()
                .containsEntry("appealOutcome", "INADMISSIBLE");
        verify(recordOutcome).execute(any());
    }

    @Test
    void theThirdVoteIsNotNeededWhenTwoAgree() {
        var appeal = voting();
        assertThat(votes()).extracting(Task::getAssignee).containsExactlyInAnyOrder("paula", "peter", "petra");

        vote("petra", 1, 0, false);
        assertThat(votes()).hasSize(2);
        vote("paula", 2, 0, true);

        assertThat(votes()).isEmpty();
        assertThat(appeal).isEnded().variables().containsEntry("appealOutcome", "UPHELD");
    }

    @Test
    void theMajorityCanDismissAnAppeal() {
        var appeal = voting();

        vote("paula", 0, 1, false);
        vote("peter", 1, 1, false);
        vote("petra", 1, 2, true);

        assertThat(appeal).isEnded().variables().containsEntry("appealOutcome", "DISMISSED");
    }

    @Test
    void withoutAMajoritySomebodyDecidesAgain() {
        var appeal = voting();

        vote("paula", 1, 0, false);
        vote("peter", 1, 1, false);
        vote("petra", 1, 1, false);

        assertThat(appeal).isEnded().variables().containsEntry("appealOutcome", "REMANDED");
    }

    @Test
    void theChairDecidesWhenThePanelTakesTooLong() {
        var appeal = voting();
        vote("paula", 1, 0, false);

        engine.passTime(Duration.ofDays(2), "Event_VotingOverdue");

        assertThat(votes()).isEmpty();
        assertThat(task("Task_DecideAsChair", appeal)).hasCandidateGroup("appeals-chair");
        complete(task("Task_DecideAsChair", appeal), Map.of("appealOutcome", "DISMISSED"));
        assertThat(appeal).isEnded().hasNotPassed("Task_CountVotes").variables()
                .containsEntry("appealOutcome", "DISMISSED");
    }

    @Test
    void aWithdrawalStopsTheVote() throws Exception {
        var appeal = voting();

        runtimeService().createMessageCorrelation("AppealWithdrawn").processInstanceBusinessKey("case-1").correlate();

        assertThat(votes()).isEmpty();
        assertThat(appeal).isEnded().hasPassed("Event_WithdrawalRecorded").variables()
                .containsEntry("appealOutcome", "WITHDRAWN");
        verify(recordOutcome, never()).execute(any());
    }

    private static ProcessInstance start() {
        return runtimeService().startProcessInstanceByKey("pt-appeal", "case-1");
    }

    private static ProcessInstance voting() {
        var appeal = start();
        complete(task("Task_CheckAdmissibility", appeal), Map.of("admissible", true));
        return appeal;
    }

    private static List<Task> votes() {
        return taskService().createTaskQuery().taskDefinitionKey("Task_CastVote").list();
    }

    private static void vote(String member, int upholdVotes, int dismissVotes, boolean majority) {
        var vote = taskService().createTaskQuery().taskAssignee(member).singleResult();
        complete(vote, Map.of("upholdVotes", upholdVotes, "dismissVotes", dismissVotes, "majority", majority));
    }
}
