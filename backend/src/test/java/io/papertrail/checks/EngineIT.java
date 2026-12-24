package io.papertrail.checks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;

import io.papertrail.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.HistoryService;
import org.operaton.bpm.engine.ManagementService;
import org.operaton.bpm.engine.RepositoryService;
import org.operaton.bpm.engine.RuntimeService;
import org.operaton.bpm.engine.TaskService;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.operaton.bpm.engine.repository.Deployment;
import org.operaton.bpm.engine.task.IdentityLink;
import org.operaton.bpm.engine.variable.value.ObjectValue;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

/** Phase 0 checks 1, 2 and 6 on PostgreSQL: shared transaction, retries and incidents, JSON lists. */
@IntegrationTest
class EngineIT {

    @Autowired
    RepositoryService repository;

    @Autowired
    RuntimeService runtime;

    @Autowired
    TaskService tasks;

    @Autowired
    ManagementService management;

    @Autowired
    HistoryService history;

    @Autowired
    EntityManager entities;

    @Autowired
    TransactionTemplate transaction;

    @Autowired
    JdbcClient jdbc;

    @MockitoBean(name = "storeRecord")
    JavaDelegate storeRecord;

    @MockitoBean(name = "sendMessage")
    JavaDelegate sendMessage;

    Deployment deployment;

    @BeforeEach
    void deploy() {
        deployment = repository.createDeployment()
                .addClasspathResource("checks/transaction-check.bpmn")
                .addClasspathResource("checks/list-check.bpmn")
                .deploy();
    }

    @AfterEach
    void cleanUp() {
        repository.deleteDeployment(deployment.getId(), true);
        jdbc.sql("delete from check_record").update();
    }

    @Test
    void domainChangeAndTaskCompletionCommitTogether() {
        var process = runtime.startProcessInstanceByKey("check-transaction");

        transaction.executeWithoutResult(status -> {
            entities.persist(new CheckRecord("1", "saved"));
            tasks.complete(openTask(process.getId()));
        });

        assertThat(records()).containsExactly("saved");
        assertThat(tasks.createTaskQuery().processInstanceId(process.getId()).count()).isZero();
        assertThat(management.createJobQuery().processInstanceId(process.getId()).count())
                .as("the async step waits as a job")
                .isOne();
    }

    @Test
    void aFailureAfterCompletingTheTaskRollsBothBack() {
        var process = runtime.startProcessInstanceByKey("check-transaction");

        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
                    entities.persist(new CheckRecord("1", "lost"));
                    entities.flush();
                    tasks.complete(openTask(process.getId()));
                    throw new IllegalStateException("late failure");
                }))
                .hasMessage("late failure");

        assertThat(records()).isEmpty();
        assertThat(openTask(process.getId())).isNotNull();
    }

    @Test
    void aFailingDelegateRollsBackTheUsersWork() throws Exception {
        var process = runtime.startProcessInstanceByKey("check-transaction");
        doAnswer(call -> {
                    entities.persist(new CheckRecord("2", "written by the delegate"));
                    throw new IllegalStateException("delegate failure");
                })
                .when(storeRecord).execute(any());

        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
                    entities.persist(new CheckRecord("1", "written by the user"));
                    tasks.complete(openTask(process.getId()));
                }))
                .hasMessageContaining("delegate failure");

        assertThat(records()).isEmpty();
        assertThat(openTask(process.getId())).isNotNull();
    }

    @Test
    void aFailingJobBecomesAnIncidentAndCanBeRetried() throws Exception {
        var process = runtime.startProcessInstanceByKey("check-transaction");
        tasks.complete(openTask(process.getId()));
        var job = management.createJobQuery().processInstanceId(process.getId()).singleResult().getId();
        doThrow(new IllegalStateException("mail server down")).when(sendMessage).execute(any());

        for (int attempt = 0; attempt < 3; attempt++) {
            assertThat(runtime.createIncidentQuery().count()).as("incidents before attempt %d", attempt).isZero();
            assertThatThrownBy(() -> management.executeJob(job)).hasMessageContaining("mail server down");
        }

        assertThat(runtime.createIncidentQuery().processInstanceId(process.getId()).singleResult().getIncidentMessage())
                .contains("mail server down");

        doNothing().when(sendMessage).execute(any());
        management.setJobRetries(job, 1);
        management.executeJob(job);

        assertThat(runtime.createIncidentQuery().count()).isZero();
        assertThat(history.createHistoricProcessInstanceQuery().processInstanceId(process.getId()).finished().count())
                .isOne();
    }

    @Test
    void listsAreStoredAsJsonAndDriveMultiInstance() {
        var process = runtime.startProcessInstanceByKey(
                "check-list", Map.of("requiredReviews", List.of("fire", "heritage")));

        ObjectValue stored = runtime.getVariableTyped(process.getId(), "requiredReviews");
        assertThat(stored.getSerializationDataFormat()).isEqualTo("application/json");
        assertThat(stored.getValueSerialized()).isEqualTo("[\"fire\",\"heritage\"]");
        assertThat(stored.getValue()).isEqualTo(List.of("fire", "heritage"));

        var reviews = tasks.createTaskQuery().processInstanceId(process.getId()).list();
        assertThat(reviews)
                .flatExtracting(task -> tasks.getIdentityLinksForTask(task.getId()))
                .extracting(IdentityLink::getGroupId)
                .containsExactlyInAnyOrder("dept-fire", "dept-heritage");

        reviews.forEach(task -> tasks.complete(task.getId()));
        assertThat(runtime.createProcessInstanceQuery().processInstanceId(process.getId()).count()).isZero();
    }

    @Test
    void anEmptyListSkipsTheMultiInstanceTask() {
        var process = runtime.startProcessInstanceByKey("check-list", Map.of("requiredReviews", List.of()));

        assertThat(process.isEnded()).isTrue();
    }

    private String openTask(String processInstanceId) {
        return tasks.createTaskQuery().processInstanceId(processInstanceId).singleResult().getId();
    }

    private List<String> records() {
        return jdbc.sql("select note from check_record").query(String.class).list();
    }
}
