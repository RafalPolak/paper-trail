package io.papertrail.enquiry;

import static io.papertrail.support.TestUsers.admin;
import static io.papertrail.support.TestUsers.applicant;
import static io.papertrail.support.TestUsers.clerk;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.papertrail.support.IntegrationTest;
import io.papertrail.support.TestJobs;
import io.papertrail.support.TestMail;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** P1 from the first request to the email, through the public API and a real database. */
@IntegrationTest
class EnquiryIT {

    private static final String ANSWER = "No, sheds below 15 square metres don't need one.";

    @Autowired
    MockMvc mvc;

    @Autowired
    TestJobs jobs;

    @Autowired
    TestMail mail;

    /** Every test has its own applicant, so tests don't see each other's data. */
    private final String alice = "alice-" + UUID.randomUUID();

    @AfterEach
    void repairMailServer() {
        mail.setDown(false);
    }

    @Test
    void anApplicantAsksAndAClerkAnswers() throws Exception {
        var enquiryId = submit();
        var taskId = taskOf(enquiryId);
        openTask(taskId, clerk("carol"))
                .andExpect(jsonPath("$.task.name").value("Answer enquiry"))
                .andExpect(jsonPath("$.task.claim").value("OPEN"))
                .andExpect(jsonPath("$.task.dueAt").isNotEmpty())
                .andExpect(jsonPath("$.context.formKey").value("pt:answer-enquiry"))
                .andExpect(jsonPath("$.context.question").value(containsString("12 square metres")));

        claim(taskId, clerk("carol")).andExpect(status().isNoContent());
        inbox("MINE", clerk("carol")).andExpect(jsonPath("$.items[*].id", hasItem(taskId)));
        inbox("GROUPS", clerk("carol")).andExpect(jsonPath("$.items[*].id", not(hasItem(taskId))));
        answer(taskId, ANSWER, clerk("carol")).andExpect(status().isNoContent());

        assertThat(mail.sentTo(alice + "@paper-trail.example")).as("sent in the background").isEmpty();
        jobs.runFor(enquiryId);

        assertThat(mail.sentTo(alice + "@paper-trail.example")).singleElement().satisfies(message -> {
            assertThat(message.getSubject()).startsWith("Answer to your enquiry EN-");
            assertThat(message.getText()).contains(ANSWER);
        });
        assertThat(jobs.isFinished(enquiryId)).isTrue();
        mvc.perform(get("/api/enquiries/{id}", enquiryId).with(applicant(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enquiry.status").value("ANSWERED"))
                .andExpect(jsonPath("$.answer").value(ANSWER))
                .andExpect(jsonPath("$.timeline[*].type")
                        .value(contains("ENQUIRY_SUBMITTED", "ENQUIRY_ANSWERED", "ANSWER_SENT")))
                .andExpect(jsonPath("$.timeline[*].actor").doesNotExist());
    }

    @Test
    void applicantsOnlySeeTheirOwnEnquiries() throws Exception {
        var enquiryId = submit();

        mvc.perform(get("/api/enquiries/mine").with(applicant(alice)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(enquiryId))
                .andExpect(jsonPath("$[0].status").value("OPEN"));
        mvc.perform(get("/api/enquiries/{id}", enquiryId).with(applicant("bob")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ENQUIRY_NOT_FOUND"));
        mvc.perform(get("/api/enquiries/mine").with(clerk("carol"))).andExpect(status().isForbidden());
    }

    @Test
    void anIncompleteEnquiryIsRejected() throws Exception {
        mvc.perform(post("/api/enquiries")
                        .with(applicant(alice))
                        .contentType(APPLICATION_JSON)
                        .content("{\"subject\": \"Shed\", \"question\": \"Why?\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyOneClerkCanClaimATask() throws Exception {
        var taskId = taskOf(submit());
        claim(taskId, clerk("carol")).andExpect(status().isNoContent());

        openTask(taskId, clerk("cathy")).andExpect(jsonPath("$.task.claim").value("COLLEAGUE"));
        claim(taskId, clerk("cathy"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TASK_ALREADY_CLAIMED"));
        answer(taskId, ANSWER, clerk("cathy"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("TASK_NOT_CLAIMED"));
    }

    @Test
    void aReleasedTaskGoesBackToTheGroup() throws Exception {
        var taskId = taskOf(submit());
        claim(taskId, clerk("carol"));
        openTask(taskId, clerk("carol")).andExpect(jsonPath("$.task.claim").value("MINE"));

        mvc.perform(delete("/api/tasks/{id}/claim", taskId).with(clerk("carol"))).andExpect(status().isNoContent());

        inbox("GROUPS", clerk("cathy")).andExpect(jsonPath("$.items[*].id", hasItem(taskId)));
        mvc.perform(delete("/api/tasks/{id}/claim", taskId).with(clerk("cathy"))).andExpect(status().isForbidden());
    }

    @Test
    void outsidersCannotEvenSeeATask() throws Exception {
        var taskId = taskOf(submit());

        openTask(taskId, applicant(alice)).andExpect(status().isNotFound());
        claim(taskId, applicant(alice))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TASK_NOT_FOUND"));
        inbox("GROUPS", applicant(alice)).andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void anAnswerThatIsTooShortLeavesTheTaskOpen() throws Exception {
        var taskId = taskOf(submit());
        claim(taskId, clerk("carol"));

        answer(taskId, "No.", clerk("carol")).andExpect(status().isBadRequest());

        openTask(taskId, clerk("carol")).andExpect(status().isOk());
    }

    @Test
    void aFinishedTaskIsGone() throws Exception {
        var taskId = taskOf(submit());
        claim(taskId, clerk("carol"));
        answer(taskId, ANSWER, clerk("carol"));

        answer(taskId, ANSWER, clerk("carol")).andExpect(status().isNotFound());
    }

    @Test
    void anAdministratorCanRetryAFailedEmail() throws Exception {
        var enquiryId = submit();
        var taskId = taskOf(enquiryId);
        claim(taskId, clerk("carol"));
        answer(taskId, ANSWER, clerk("carol"));
        mail.setDown(true);
        jobs.failUntilIncident(enquiryId);

        var incidents = mvc.perform(get("/api/admin/incidents").with(admin()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<String> ids = JsonPath.read(incidents, "$[?(@.businessKey == '%s')].id".formatted(enquiryId));
        assertThat(ids).hasSize(1);
        assertThat(JsonPath.<List<String>>read(incidents, "$[?(@.id == '%s')].message".formatted(ids.getFirst())))
                .containsExactly("mail server down");
        assertThat(JsonPath.<List<String>>read(incidents, "$[?(@.id == '%s')].step".formatted(ids.getFirst())))
                .containsExactly("Task_SendAnswer");
        mvc.perform(post("/api/admin/incidents/{id}/retry", ids.getFirst()).with(clerk("carol")))
                .andExpect(status().isForbidden());

        mail.setDown(false);
        mvc.perform(post("/api/admin/incidents/{id}/retry", ids.getFirst()).with(admin()))
                .andExpect(status().isNoContent());
        jobs.runFor(enquiryId);

        assertThat(mail.sentTo(alice + "@paper-trail.example")).hasSize(1);
        assertThat(jobs.isFinished(enquiryId)).isTrue();
        mvc.perform(post("/api/admin/incidents/{id}/retry", ids.getFirst()).with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INCIDENT_NOT_FOUND"));
    }

    private String submit() throws Exception {
        var response = mvc.perform(post("/api/enquiries")
                        .with(applicant(alice))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "subject": "Garden shed",
                                  "question": "Do I need a permit for a shed of 12 square metres?"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private String taskOf(String enquiryId) throws Exception {
        var reference = JsonPath.read(
                mvc.perform(get("/api/enquiries/{id}", enquiryId).with(applicant(alice)))
                        .andReturn().getResponse().getContentAsString(),
                "$.enquiry.reference");
        var page = inbox("GROUPS", clerk("carol")).andReturn().getResponse().getContentAsString();
        return JsonPath.<List<String>>read(page, "$.items[?(@.reference == '%s')].id".formatted(reference))
                .getFirst();
    }

    private ResultActions inbox(String scope, RequestPostProcessor user) throws Exception {
        return mvc.perform(get("/api/tasks").param("scope", scope).param("size", "100").with(user))
                .andExpect(status().isOk());
    }

    private ResultActions openTask(String taskId, RequestPostProcessor user) throws Exception {
        return mvc.perform(get("/api/tasks/{id}", taskId).with(user));
    }

    private ResultActions claim(String taskId, RequestPostProcessor user) throws Exception {
        return mvc.perform(post("/api/tasks/{id}/claim", taskId).with(user));
    }

    private ResultActions answer(String taskId, String answer, RequestPostProcessor user) throws Exception {
        return mvc.perform(post("/api/tasks/{id}/completion", taskId)
                .with(user)
                .contentType(APPLICATION_JSON)
                .content("{\"formKey\": \"pt:answer-enquiry\", \"answer\": \"%s\"}".formatted(answer)));
    }
}
