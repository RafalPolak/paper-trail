package io.papertrail.monitoring;

import static io.papertrail.support.TestUsers.admin;
import static io.papertrail.support.TestUsers.applicant;
import static io.papertrail.support.TestUsers.clerk;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.papertrail.support.IntegrationTest;
import io.papertrail.support.PermitJourney;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.ResultActions;

/** What administrators see of the running processes, through the public API and a real database. */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class MonitorIT extends PermitJourney {

    @Test
    void allSevenProcessesAreListed() throws Exception {
        var before = running("pt-permit-application");

        submitWithoutDocuments();

        assertThat(running("pt-permit-application")).isEqualTo(before + 1);
        ask("/api/admin/processes").andExpect(jsonPath("$[?(@.key =~ /pt-.*/)].name").value(contains(
                "Appeal",
                "Applicant verification",
                "Document check",
                "General enquiry",
                "Permit application",
                "Renewal reminders",
                "Site inspection")));
    }

    @Test
    void runningCasesHaveReadableNames() throws Exception {
        var id = submitWithoutDocuments();
        var reference = JsonPath.<String>read(body(application(id)), "$.application.reference");

        for (var process : List.of("pt-permit-application", "pt-document-check")) {
            var instances = body(ask("/api/admin/processes/%s/instances?size=100".formatted(process))
                    .andExpect(jsonPath("$.total").value(greaterThanOrEqualTo(1)))
                    .andExpect(jsonPath("$.items[0].startedAt").isNotEmpty()));
            assertThat(JsonPath.<List<String>>read(
                            instances, "$.items[?(@.businessKey == '%s' && @.stuck == false)].caseName".formatted(id)))
                    .containsExactly(reference);
        }
        ask("/api/admin/processes/pt-permit-application/instances?size=1")
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].businessKey").value(id));
        ask("/api/admin/cases/" + id)
                .andExpect(jsonPath("$.caseName").value(reference))
                .andExpect(jsonPath("$.processes[*].name").value(contains("Permit application", "Document check")))
                .andExpect(jsonPath("$.processes[*].over").value(contains(false, false)))
                .andExpect(jsonPath("$.processes[1].activeSteps").value(contains("Task_VerifyDocuments")));
        ask("/api/admin/cases/unknown")
                .andExpect(jsonPath("$.caseName").doesNotExist())
                .andExpect(jsonPath("$.processes").isEmpty());
    }

    @Test
    void everyKindOfCaseHasAName() throws Exception {
        mvc.perform(post("/api/enquiries")
                        .with(applicant(alice))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"subject": "Fence", "question": "May I build a fence?"}
                                """))
                .andExpect(status().isCreated());

        ask("/api/admin/processes/pt-enquiry/instances?size=1")
                .andExpect(jsonPath("$.items[0].caseName").value(startsWith("EN-")));
    }

    /** The engine reports the failure for the main process, too. Nobody could retry that second entry. */
    @Test
    void aFailureInACalledProcessIsListedOnceAndCanBeRetried(CapturedOutput output) throws Exception {
        var id = submitWithoutDocuments();
        jobs.fireTimer(id, "Event_CheckOverdue");
        mail.setDown(true);
        jobs.failUntilIncident(id);
        var stuckBefore = metric("papertrail.steps.stuck");
        assertThat(output).containsOnlyOnce("is stuck. Case " + id);

        var incidents = body(ask("/api/admin/incidents"));
        var mine = "$[?(@.businessKey == '%s')]".formatted(id);
        assertThat(JsonPath.<List<String>>read(incidents, mine + ".stepName")).containsExactly("Remind clerks");
        assertThat(JsonPath.<List<String>>read(incidents, mine + ".processName")).containsExactly("Document check");
        assertThat(JsonPath.<List<String>>read(incidents, mine + ".caseName").getFirst()).startsWith("PT-");
        for (var process : List.of("pt-permit-application", "pt-document-check")) {
            var instances = body(ask("/api/admin/processes/%s/instances?size=100".formatted(process)));
            assertThat(JsonPath.<List<Boolean>>read(instances, "$.items[?(@.businessKey == '%s')].stuck".formatted(id)))
                    .as(process)
                    .containsExactly(true);
        }
        assertThat(JsonPath.<List<Integer>>read(
                                body(ask("/api/admin/processes")), "$[?(@.key == 'pt-document-check')].stuck")
                        .getFirst())
                .isPositive();

        mail.setDown(false);
        mvc.perform(post("/api/admin/incidents/{id}/retry", JsonPath.<List<String>>read(incidents, mine + ".id").getFirst())
                        .with(admin()))
                .andExpect(status().isNoContent());
        jobs.runFor(id);

        assertThat(JsonPath.<List<String>>read(body(ask("/api/admin/incidents")), mine + ".id")).isEmpty();
        assertThat(metric("papertrail.steps.stuck")).isEqualTo(stuckBefore - 1);
    }

    @Test
    void numbersForAMonitoringSystemAreOnlyForAdministrators() throws Exception {
        submitWithoutDocuments();

        assertThat(metric("papertrail.processes.running")).isPositive();
        mvc.perform(get("/actuator/metrics").with(clerk("carol"))).andExpect(status().isForbidden());
        mvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
    }

    @Test
    void theMonitorIsOnlyForAdministrators() throws Exception {
        for (var path : List.of(
                "/api/admin/processes", "/api/admin/processes/pt-enquiry/instances", "/api/admin/cases/1")) {
            mvc.perform(get(path).with(SAM)).andExpect(status().isForbidden());
        }
    }

    private ResultActions ask(String path) throws Exception {
        return mvc.perform(get(path).with(admin())).andExpect(status().isOk());
    }

    private int running(String processKey) throws Exception {
        return JsonPath.<List<Integer>>read(
                        body(ask("/api/admin/processes")), "$[?(@.key == '%s')].running".formatted(processKey))
                .getFirst();
    }

    private double metric(String name) throws Exception {
        return JsonPath.<Number>read(body(ask("/actuator/metrics/" + name)), "$.measurements[0].value").doubleValue();
    }

    private static String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString();
    }
}
