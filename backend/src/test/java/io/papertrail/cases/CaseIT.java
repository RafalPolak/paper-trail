package io.papertrail.cases;

import static io.papertrail.support.TestUsers.admin;
import static io.papertrail.support.TestUsers.applicant;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** What staff see of an application, and what supervisors do next to its process. */
@IntegrationTest
class CaseIT extends PermitJourney {

    @Test
    void staffFindOpenAndClosedCases() throws Exception {
        var draft = draft();
        var open = submitWithoutDocuments();
        var closed = submitWithoutDocuments(open);

        assertThat(listed(true)).contains(open).doesNotContain(closed, draft);
        assertThat(listed(false)).contains(closed).doesNotContain(open, draft);
        openCase(draft, OSCAR).andExpect(status().isNotFound());
        mvc.perform(get("/api/cases").param("size", "1").with(OSCAR))
                .andExpect(jsonPath("$.items.length()").value(1));
    }

    /** A second application, already withdrawn. */
    private String submitWithoutDocuments(String other) throws Exception {
        var id = draft();
        assertThat(id).isNotEqualTo(other);
        submitAndPay(id);
        withdraw(id).andExpect(status().isNoContent());
        return id;
    }

    @Test
    void theCaseFileShowsWhoDidWhat() throws Exception {
        var id = readyToDecide();
        complete(claimTask(id, OSCAR), OSCAR, "decide-application", "\"approved\": true").andExpect(status().isNoContent());

        openCase(id, SAM)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicantName").isNotEmpty())
                .andExpect(jsonPath("$.riskLevel").value("LOW"))
                .andExpect(jsonPath("$.fee").value(148))
                .andExpect(jsonPath("$.decision.approved").value(true))
                .andExpect(jsonPath("$.decision.decidedBy").value("oscar"))
                .andExpect(jsonPath("$.decision.signedBy").doesNotExist())
                .andExpect(jsonPath("$.permit.number").isNotEmpty())
                .andExpect(jsonPath("$.timeline[?(@.type == 'DECISION_MADE')].actor").value(contains("oscar")));
        application(id)
                .andExpect(jsonPath("$.timeline[*].type").value(not(hasItems("DECISION_MADE"))))
                .andExpect(jsonPath("$.timeline[*].actor").isEmpty());
    }

    @Test
    void departmentsWriteForStaffOnly() throws Exception {
        verifyIdentity();
        var id = draft(data().replace("\"floodZone\": false", "\"floodZone\": true"));
        uploadAll(id);
        submitAndPay(id);
        decide(claimTask(id), "\"problems\": []");

        review(id, ETHAN, "REJECT").andExpect(status().isNoContent());

        mvc.perform(get("/api/cases/{id}/reviews", id).with(OSCAR))
                .andExpect(jsonPath("$[0].department").value("ENVIRONMENT"))
                .andExpect(jsonPath("$[0].recommendation").value("REJECT"))
                .andExpect(jsonPath("$[0].comments").value("We looked at the plans."))
                .andExpect(jsonPath("$[0].reviewer").value("ethan"));
        mvc.perform(get("/api/cases/{id}/reviews", id).with(applicant(alice))).andExpect(status().isForbidden());
    }

    @Test
    void theDiagramsShowWhereTheCaseIs() throws Exception {
        verifyIdentity();
        var id = draft();
        submit(id);
        mail.setDown(true);
        jobs.failUntilIncident(id);
        processes(id)
                .andExpect(jsonPath("$[*].name").value(contains("Permit application")))
                .andExpect(jsonPath("$[0].activeSteps").value(contains("Task_WaitForFee")))
                .andExpect(jsonPath("$[0].failedSteps").value(contains("Task_RequestFee")));

        pay(id);

        processes(id)
                .andExpect(jsonPath("$[*].name").value(contains("Permit application", "Document check")))
                .andExpect(jsonPath("$[0].activeSteps").value(hasItems("Task_AssessApplication", "Task_DocumentCheck")))
                .andExpect(jsonPath("$[0].completedSteps").value(hasItems("Task_WaitForFee", "Task_BookFee")))
                .andExpect(jsonPath("$[0].completedSteps").value(not(hasItems("Task_AssessApplication"))))
                .andExpect(jsonPath("$[1].activeSteps").value(contains("Task_VerifyDocuments")))
                .andExpect(jsonPath("$[1].failedSteps").isEmpty());
        assertThat(JsonPath.<String>read(body(processes(id)), "$[1].diagram")).contains("pt-document-check");

        withdraw(id);
        processes(id)
                .andExpect(jsonPath("$[1].activeSteps").isEmpty())
                .andExpect(jsonPath("$[1].completedSteps").value(not(hasItems("Task_VerifyDocuments"))));
    }

    @Test
    void aSupervisorLooksAtAnOverdueCase() throws Exception {
        var id = submitWithoutDocuments();
        jobs.fireTimer(id, "Event_CaseOverdue");
        var taskId = claimTask(id, SAM);
        openTask(taskId, SAM)
                .andExpect(jsonPath("$.context.status").value("IN_DOCUMENT_CHECK"))
                .andExpect(jsonPath("$.context.createdAt").isNotEmpty());

        complete(taskId, SAM, "review-overdue-case", "\"note\": \"Carol is back on Monday.\"")
                .andExpect(status().isNoContent());

        openCase(id, OSCAR)
                .andExpect(jsonPath("$.notes[0].kind").value("OVERDUE_CASE"))
                .andExpect(jsonPath("$.notes[0].text").value("Carol is back on Monday."))
                .andExpect(jsonPath("$.notes[0].author").value("sam"));
        application(id)
                .andExpect(jsonPath("$.application.status").value("IN_DOCUMENT_CHECK"))
                .andExpect(jsonPath("$.timeline[*].type").value(not(hasItems("OVERDUE_CASE_REVIEWED"))));
    }

    @Test
    void everyOpenCaseIsCheckedAgainstAMoratorium() throws Exception {
        var affected = submitWithoutDocuments();
        var notAffected = draft();
        submitAndPay(notAffected);
        declare(OSCAR).andExpect(status().isForbidden());

        declare(admin()).andExpect(status().isNoContent());
        mvc.perform(get("/api/admin/moratoriums").with(admin()))
                .andExpect(jsonPath("$[0].reason").value("The dam upstream is damaged."))
                .andExpect(jsonPath("$[0].declaredBy").value("adam"))
                .andExpect(jsonPath("$[0].declaredAt").isNotEmpty());
        mvc.perform(get("/api/admin/moratoriums").with(OSCAR)).andExpect(status().isForbidden());

        for (var id : List.of(affected, notAffected)) {
            jobs.runFor(id);
            var taskId = claimTask(id, SAM);
            openTask(taskId, SAM)
                    .andExpect(jsonPath("$.context.reason").value("The dam upstream is damaged."))
                    .andExpect(jsonPath("$.context.declaredAt").isNotEmpty());
            complete(taskId, SAM, "assess-moratorium", "\"affected\": %s, \"note\": \"I checked the map.\""
                            .formatted(id.equals(affected)))
                    .andExpect(status().isNoContent());
        }

        openCase(affected, OSCAR).andExpect(jsonPath("$.notes[*].kind").value(contains("MORATORIUM_AFFECTED")));
        openCase(notAffected, OSCAR).andExpect(jsonPath("$.notes[*].kind").value(contains("MORATORIUM_NOT_AFFECTED")));
        application(affected).andExpect(jsonPath("$.application.status").value("IN_DOCUMENT_CHECK"));
    }

    /** Page number times page size must stay a number the database understands. */
    @Test
    void aPageFarBeyondTheEndIsRefused() throws Exception {
        mvc.perform(get("/api/cases").param("page", "2147483647").param("size", "101").with(OSCAR))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.detail").value(allOf(containsString("page "), containsString("size "))));
        mvc.perform(get("/api/tasks").param("scope", "MINE").param("page", "2147483647").with(OSCAR))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/processes/pt-enquiry/instances").param("page", "2147483647").with(admin()))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/cases").param("page", "100000").with(OSCAR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void casesAreOnlyForCaseStaff() throws Exception {
        var id = submitWithoutDocuments();

        for (var outsider : List.of(applicant(alice), IVAN, admin())) {
            openCase(id, outsider).andExpect(status().isForbidden());
            mvc.perform(get("/api/cases").with(outsider)).andExpect(status().isForbidden());
            mvc.perform(get("/api/cases/{id}/processes", id).with(outsider)).andExpect(status().isForbidden());
        }
    }

    private ResultActions openCase(String id, RequestPostProcessor user) throws Exception {
        return mvc.perform(get("/api/cases/{id}", id).with(user));
    }

    private ResultActions processes(String id) throws Exception {
        return mvc.perform(get("/api/cases/{id}/processes", id).with(OSCAR)).andExpect(status().isOk());
    }

    private ResultActions declare(RequestPostProcessor user) throws Exception {
        return mvc.perform(post("/api/admin/moratoriums")
                .with(user)
                .contentType(APPLICATION_JSON)
                .content("{\"reason\": \"The dam upstream is damaged.\"}"));
    }

    private List<String> listed(boolean open) throws Exception {
        var page = mvc.perform(get("/api/cases")
                .param("open", String.valueOf(open))
                .param("size", "100")
                .with(OSCAR));
        return JsonPath.read(body(page), "$.items[*].application.id");
    }

    private static String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString();
    }
}
