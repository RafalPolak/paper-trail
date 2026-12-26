package io.papertrail.workflow.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.papertrail.workflow.Incidents.Incident;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.impl.cfg.StandaloneInMemProcessEngineConfiguration;
import org.operaton.bpm.model.bpmn.Bpmn;
import org.operaton.bpm.model.bpmn.BpmnModelInstance;

/** Steps that our models don't have today, but may have one day. The list must survive them. */
class EngineIncidentsTest {

    private final ProcessEngine engine = new StandaloneInMemProcessEngineConfiguration()
            .setProcessEngineName("incidents")
            .setJdbcUrl("jdbc:h2:mem:incidents;DB_CLOSE_DELAY=1000")
            .buildProcessEngine();
    private final EngineIncidents incidents = new EngineIncidents(
            engine.getRuntimeService(),
            engine.getRepositoryService(),
            engine.getManagementService(),
            new BusinessKeys(engine.getRuntimeService()),
            new EngineUser(engine.getIdentityService()));

    @BeforeEach
    void nothingIsStuck() {
        assertThat(incidents.findOpen()).isEmpty();
    }

    @AfterEach
    void close() {
        engine.close();
    }

    @Test
    void aStepThatRunsSeveralTimesHasTheNameFromTheDiagram() {
        fail(Bpmn.createExecutableProcess("test")
                .name("Test")
                .startEvent()
                .serviceTask("Task_Repeat")
                .name("Remind everybody")
                .operatonAsyncBefore()
                .operatonExpression("${nobody.knows()}")
                .multiInstance()
                .cardinality("${unknown}")
                .multiInstanceDone()
                .endEvent()
                .done());

        assertThat(incidents.findOpen()).singleElement().satisfies(incident -> {
            assertThat(incident.step()).as("what the engine calls it").isEqualTo("Task_Repeat#multiInstanceBody");
            assertThat(incident.stepName()).isEqualTo("Remind everybody");
        });
    }

    @Test
    void aStepWithoutANameIsListedWithItsId() {
        fail(Bpmn.createExecutableProcess("test")
                .name("Test")
                .startEvent()
                .serviceTask("Task_Nameless")
                .operatonAsyncBefore()
                .operatonExpression("${nobody.knows()}")
                .endEvent()
                .done());

        assertThat(incidents.findOpen()).extracting(Incident::stepName).containsExactly("Task_Nameless");
    }

    private void fail(BpmnModelInstance model) {
        engine.getRepositoryService().createDeployment().addModelInstance("test.bpmn", model).deploy();
        engine.getRuntimeService().startProcessInstanceByKey("test", "case-1");
        var jobs = engine.getManagementService();
        var jobId = jobs.createJobQuery().singleResult().getId();
        while (jobs.createJobQuery().jobId(jobId).singleResult().getRetries() > 0) {
            assertThat(catchThrowable(() -> jobs.executeJob(jobId))).isNotNull();
        }
    }
}
