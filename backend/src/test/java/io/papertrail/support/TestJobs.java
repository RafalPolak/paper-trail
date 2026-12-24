package io.papertrail.support;

import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.runtime.Job;

/** Runs background steps on demand, because the job executor is switched off in tests. */
public class TestJobs {

    private final ProcessEngine engine;

    TestJobs(ProcessEngine engine) {
        this.engine = engine;
    }

    /** Runs the one waiting background step of a case. Throws what the step throws. */
    public void runFor(String businessKey) {
        engine.getManagementService().executeJob(jobOf(businessKey).getId());
    }

    /** Runs it until the engine gives up and raises an incident. */
    public void failUntilIncident(String businessKey) {
        while (jobOf(businessKey).getRetries() > 0) {
            try {
                runFor(businessKey);
                throw new AssertionError("The step should have failed");
            } catch (RuntimeException expected) {
                // Counts as one failed attempt.
            }
        }
    }

    public boolean isFinished(String businessKey) {
        return engine.getHistoryService()
                        .createHistoricProcessInstanceQuery()
                        .processInstanceBusinessKey(businessKey)
                        .finished()
                        .count()
                > 0;
    }

    private Job jobOf(String businessKey) {
        var instance = engine.getRuntimeService()
                .createProcessInstanceQuery()
                .processInstanceBusinessKey(businessKey)
                .singleResult();
        return engine.getManagementService()
                .createJobQuery()
                .processInstanceId(instance.getId())
                .singleResult();
    }
}
