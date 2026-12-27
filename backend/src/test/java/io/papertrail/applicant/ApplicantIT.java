package io.papertrail.applicant;

import static io.papertrail.support.TestUsers.admin;
import static io.papertrail.support.TestUsers.applicant;
import static io.papertrail.support.TestUsers.clerk;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.papertrail.support.IntegrationTest;
import io.papertrail.support.TestJobs;
import io.papertrail.support.TestMail;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** P2 through the public API and a real database. */
@IntegrationTest
class ApplicantIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    TestJobs jobs;

    @Autowired
    TestMail mail;

    @Autowired
    JdbcClient jdbc;

    /** Every test has its own applicant and document, so tests don't look like duplicates of each other. */
    private final String username = "applicant-" + UUID.randomUUID();

    private final String accountName = "Applicant" + username.substring("applicant".length());
    private final String otherName = "Bertha " + username;
    private final String document = randomDocument();

    @Test
    void beforeTheFirstSubmissionThereIsNothingToShow() throws Exception {
        profile()
                .andExpect(jsonPath("$.status").value("NOT_SUBMITTED"))
                .andExpect(jsonPath("$.details").doesNotExist())
                .andExpect(jsonPath("$.timeline").isEmpty());
    }

    @Test
    void anOrdinaryApplicantIsVerifiedWithinTheRequest() throws Exception {
        submit(accountName, document)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VERIFIED"))
                .andExpect(jsonPath("$.timeline[*].type").value(contains("PROFILE_SUBMITTED", "APPLICANT_VERIFIED")));

        assertThat(jobs.isFinished(profileId())).isTrue();
        submit(accountName, document)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_VERIFIED"));
    }

    /** A double click. Nobody gets two profiles, and nobody sees an error page. */
    @Test
    void twoFirstSubmissionsAtTheSameMomentCreateOneProfile() throws Exception {
        try (var people = Executors.newFixedThreadPool(2)) {
            var start = new CyclicBarrier(2);
            Callable<Integer> submission = () -> {
                start.await();
                return submit(accountName, document).andReturn().getResponse().getStatus();
            };
            var answers = new ArrayList<Integer>();
            for (var result : people.invokeAll(List.of(submission, submission))) {
                answers.add(result.get());
            }
            assertThat(answers).containsExactlyInAnyOrder(200, 409);
        }

        profile().andExpect(jsonPath("$.status").value("VERIFIED"));
    }

    @Test
    void aClerkConfirmsAnApplicantWithAnotherName() throws Exception {
        submit(otherName, document).andExpect(jsonPath("$.status").value("IN_VERIFICATION"));
        submit(otherName, document)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VERIFICATION_RUNNING"));
        mvc.perform(get("/api/admin/processes/pt-applicant-verification/instances").param("size", "1").with(admin()))
                .andExpect(jsonPath("$.items[0].caseName").value(startsWith("AP-")));

        var taskId = claimTask();
        mvc.perform(get("/api/tasks/{id}", taskId).with(clerk("carol")))
                .andExpect(jsonPath("$.task.title").value(otherName))
                .andExpect(jsonPath("$.task.dueAt").isNotEmpty())
                .andExpect(jsonPath("$.context.formKey").value("pt:verify-identity"))
                .andExpect(jsonPath("$.context.accountName").value(accountName))
                .andExpect(jsonPath("$.context.details.documentNumber").value(document))
                .andExpect(jsonPath("$.context.findings").value(contains("NAME_DIFFERS")));
        decide(taskId, "\"verified\": true").andExpect(status().isNoContent());

        profile()
                .andExpect(jsonPath("$.status").value("VERIFIED"))
                .andExpect(jsonPath("$.timeline[*].type")
                        .value(contains("PROFILE_SUBMITTED", "IDENTITY_CONFIRMED", "APPLICANT_VERIFIED")))
                .andExpect(jsonPath("$.timeline[*].actor").doesNotExist());
    }

    @Test
    void aRejectedApplicantLearnsWhyAndCanTryAgain() throws Exception {
        submit(otherName, document);
        var profileId = profileId();
        decide(claimTask(), "\"verified\": false, \"reason\": \"This is not the name in your account.\"")
                .andExpect(status().isNoContent());
        jobs.runFor(profileId);

        assertThat(mail.sentTo(username + "@paper-trail.example")).singleElement()
                .satisfies(message -> assertThat(message.getText()).contains("not the name in your account"));
        profile()
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("This is not the name in your account."));

        submit(accountName, document).andExpect(jsonPath("$.status").value("IN_VERIFICATION"));
        var secondTask = claimTask();
        mvc.perform(get("/api/tasks/{id}", secondTask).with(clerk("carol")))
                .andExpect(jsonPath("$.context.findings").value(contains("REJECTED_BEFORE")));
        decide(secondTask, "\"verified\": false, \"reason\": \"The document has expired.\"");
        jobs.runFor(profileId);

        assertThat(mail.sentTo(username + "@paper-trail.example")).as("every rejection is sent").hasSize(2);
    }

    @Test
    void aRejectionWithoutAReasonIsRefusedAndTheTaskStaysOpen() throws Exception {
        submit(otherName, document);
        var taskId = claimTask();

        decide(taskId, "\"verified\": false")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REASON_MISSING"));

        profile().andExpect(jsonPath("$.status").value("IN_VERIFICATION"));
        mvc.perform(get("/api/tasks/{id}", taskId).with(clerk("carol"))).andExpect(status().isOk());
    }

    @Test
    void usingSomeoneElsesDocumentNeedsAManualCheck() throws Exception {
        submit(accountName, document).andExpect(jsonPath("$.status").value("VERIFIED"));
        var other = "other-" + UUID.randomUUID();

        // Typed differently, but the same document
        submitAs(other, "Other" + other.substring("other".length()), document.toLowerCase().substring(0, 4) + "-" + document.substring(4))
                .andExpect(jsonPath("$.status").value("IN_VERIFICATION"));

        assertThat(findingsOf(other)).containsExactly("DOCUMENT_IN_USE");
    }

    @Test
    void aSecondAccountOfTheSamePersonNeedsAManualCheck() throws Exception {
        submit(accountName, document).andExpect(jsonPath("$.status").value("VERIFIED"));
        var other = "other-" + UUID.randomUUID();

        submitAs(other, accountName.toUpperCase(), randomDocument())
                .andExpect(jsonPath("$.status").value("IN_VERIFICATION"));

        assertThat(findingsOf(other)).containsExactlyInAnyOrder("NAME_DIFFERS", "SAME_PERSON");
    }

    @Test
    void invalidDetailsAreRefused() throws Exception {
        submit(accountName, "??").andExpect(status().isBadRequest());
        mvc.perform(put("/api/applicant-profile")
                        .with(applicant(username))
                        .contentType(APPLICATION_JSON)
                        .content(details(accountName, document).replace("1988-04-12", "2999-01-01")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DATE_OF_BIRTH_IN_FUTURE"));
    }

    @Test
    void staffHaveNoProfile() throws Exception {
        mvc.perform(get("/api/applicant-profile").with(clerk("carol"))).andExpect(status().isForbidden());
    }

    private ResultActions submit(String fullName, String documentNumber) throws Exception {
        return submitAs(username, fullName, documentNumber);
    }

    private ResultActions submitAs(String user, String fullName, String documentNumber) throws Exception {
        return mvc.perform(put("/api/applicant-profile")
                .with(applicant(user))
                .contentType(APPLICATION_JSON)
                .content(details(fullName, documentNumber)));
    }

    private static String details(String fullName, String documentNumber) {
        return """
                {
                  "fullName": "%s",
                  "dateOfBirth": "1988-04-12",
                  "street": "12 Mill Lane",
                  "postalCode": "10115",
                  "city": "Riverton",
                  "documentType": "IDENTITY_CARD",
                  "documentNumber": "%s"
                }
                """.formatted(fullName, documentNumber);
    }

    private ResultActions profile() throws Exception {
        return mvc.perform(get("/api/applicant-profile").with(applicant(username))).andExpect(status().isOk());
    }

    private String profileId() {
        return jdbc.sql("select id from applicant where username = ?").param(username).query(String.class).single();
    }

    private List<String> findingsOf(String user) {
        return jdbc.sql("""
                        select finding from applicant_finding
                        join applicant on applicant.id = applicant_id
                        where username = ?
                        """)
                .param(user)
                .query(String.class)
                .list();
    }

    private String claimTask() throws Exception {
        var reference = jdbc.sql("select reference from applicant where username = ?")
                .param(username)
                .query(String.class)
                .single();
        var page = mvc.perform(get("/api/tasks").param("scope", "GROUPS").param("size", "100").with(clerk("carol")))
                .andExpect(jsonPath("$.items[*].reference", hasItem(reference)))
                .andReturn().getResponse().getContentAsString();
        var taskId = JsonPath.<List<String>>read(page, "$.items[?(@.reference == '%s')].id".formatted(reference))
                .getFirst();
        mvc.perform(post("/api/tasks/{id}/claim", taskId).with(clerk("carol"))).andExpect(status().isNoContent());
        return taskId;
    }

    private ResultActions decide(String taskId, String decision) throws Exception {
        return mvc.perform(post("/api/tasks/{id}/completion", taskId)
                .with(clerk("carol"))
                .contentType(APPLICATION_JSON)
                .content("{\"formKey\": \"pt:verify-identity\", %s}".formatted(decision)));
    }

    private static String randomDocument() {
        return "ID" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }
}
