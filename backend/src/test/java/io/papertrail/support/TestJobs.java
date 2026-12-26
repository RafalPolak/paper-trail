package io.papertrail.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.runtime.Job;
import org.operaton.bpm.engine.runtime.JobQuery;
import org.operaton.bpm.engine.runtime.ProcessInstance;

/**
 * Runs background steps and timers on demand, because the job executor is switched off in tests. A case
 * includes the processes that its process has called.
 */
public class TestJobs {

    private final ProcessEngine engine;

    TestJobs(ProcessEngine engine) {
        this.engine = engine;
    }

    /** Runs the one waiting background step of a case. Throws what the step throws. */
    public void runFor(String businessKey) {
        engine.getManagementService().executeJob(stepOf(businessKey).getId());
    }

    /** Runs it until the engine gives up and raises an incident. */
    public void failUntilIncident(String businessKey) {
        while (stepOf(businessKey).getRetries() > 0) {
            try {
                runFor(businessKey);
            } catch (RuntimeException expected) {
                continue; // Counts as one failed attempt.
            }
            throw new AssertionError("The step should have failed");
        }
    }

    /** Fires a timer before its time. */
    public void fireTimer(String businessKey, String timerEventId) {
        engine.getManagementService().executeJob(
                single(businessKey, jobs().timers().activityId(timerEventId)).getId());
    }

    /** Starts a process that normally waits for its time. */
    public void fireStartTimer(String startEventId) {
        engine.getManagementService()
                .executeJob(jobs().timers().activityId(startEventId).singleResult().getId());
    }

    /** Runs one background step after the other until the process waits for a person or ends. */
    public void runUntilIdle(String businessKey) {
        for (var steps = of(businessKey, jobs().messages()); !steps.isEmpty();
                steps = of(businessKey, jobs().messages())) {
            engine.getManagementService().executeJob(steps.getFirst().getId());
        }
    }

    /** Runs all waiting background steps of a case. */
    public void runAllFor(String businessKey) {
        of(businessKey, jobs().messages()).forEach(step -> engine.getManagementService().executeJob(step.getId()));
    }

    /** Whether the main process of the case is over. */
    public boolean isFinished(String businessKey) {
        return engine.getHistoryService()
                        .createHistoricProcessInstanceQuery()
                        .processInstanceBusinessKey(businessKey)
                        .rootProcessInstances()
                        .finished()
                        .count()
                > 0;
    }

    private Job stepOf(String businessKey) {
        return single(businessKey, jobs().messages());
    }

    private JobQuery jobs() {
        return engine.getManagementService().createJobQuery();
    }

    private Job single(String businessKey, JobQuery query) {
        var found = of(businessKey, query);
        assertThat(found).as("waiting jobs of %s", businessKey).hasSize(1);
        return found.getFirst();
    }

    private List<Job> of(String businessKey, JobQuery query) {
        var instances = engine.getRuntimeService()
                .createProcessInstanceQuery()
                .processInstanceBusinessKey(businessKey)
                .list()
                .stream()
                .map(ProcessInstance::getId)
                .toList();
        return query.list().stream().filter(job -> instances.contains(job.getProcessInstanceId())).toList();
    }
}
