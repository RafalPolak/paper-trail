package io.papertrail.permit;

import static io.papertrail.support.TestUsers.applicant;
import static io.papertrail.support.TestUsers.clerk;
import static io.papertrail.support.TestUsers.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.papertrail.identity.Role;
import io.papertrail.support.IntegrationTest;
import io.papertrail.support.TestJobs;
import io.papertrail.support.TestMail;
import io.papertrail.workflow.ProcessMessage;
import io.papertrail.workflow.Processes;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** P5 and the document check it calls (P3), through the public API and a real database. */
@IntegrationTest
class PermitApplicationIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    TestJobs jobs;

    @Autowired
    TestMail mail;

    @Autowired
    Processes processes;

    private final String alice = "alice-" + UUID.randomUUID();
    private final String email = alice + "@paper-trail.example";

    @AfterEach
    void repairMailServer() {
        mail.setDown(false);
    }

    @Test
    void aCompleteApplicationGoesIntoReview() throws Exception {
        verifyIdentity();
        var id = draft();
        upload(id, "OWNERSHIP_PROOF", "deed.pdf", pdf("deed")).andExpect(status().isNoContent());
        upload(id, "PHOTOS", "blurred.pdf", pdf("blurred")).andExpect(status().isNoContent());
        upload(id, "PHOTOS", "photos.pdf", pdf("sharp")).andExpect(status().isNoContent());
        submit(id).andExpect(status().isNoContent());
        application(id).andExpect(jsonPath("$.application.status").value("IN_DOCUMENT_CHECK"));

        var taskId = claimTask(id);
        mvc.perform(get("/api/tasks/{id}", taskId).with(clerk("carol")))
                .andExpect(jsonPath("$.task.title").value("12 Mill Lane, 10115 Riverton"))
                .andExpect(jsonPath("$.context.applicationId").value(id))
                .andExpect(jsonPath("$.context.data.permitType").value("RENOVATION"))
                .andExpect(jsonPath("$.context.slots[*].document.filename")
                        .value(containsInAnyOrder("deed.pdf", "photos.pdf")))
                .andExpect(jsonPath("$.context.tryLeft").value(true))
                .andExpect(jsonPath("$.context.previousNote").doesNotExist());
        decide(taskId, "\"problems\": []").andExpect(status().isNoContent());

        assertThat(jobs.isFinished(id)).isTrue();
        application(id)
                .andExpect(jsonPath("$.application.status").value("IN_REVIEW"))
                .andExpect(jsonPath("$.timeline[*].type")
                        .value(contains("APPLICATION_SUBMITTED", "IN_DOCUMENT_CHECK", "IN_REVIEW")));
    }

    @Test
    void theApplicantSendsMissingAndUnreadableDocumentsAgain() throws Exception {
        verifyIdentity();
        var id = draft();
        upload(id, "OWNERSHIP_PROOF", "deed.pdf", pdf("unreadable"));
        submit(id);

        var taskId = claimTask(id);
        decide(taskId, "\"problems\": []")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DOCUMENTS_MISSING"));
        decide(taskId, "\"problems\": [\"SITE_PLAN\", \"PHOTOS\"], \"note\": \"Please send these.\"")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DOCUMENT_NOT_NEEDED"));
        decide(taskId, "\"problems\": [\"PHOTOS\", \"OWNERSHIP_PROOF\"], \"note\": \"We can't read the deed.\"")
                .andExpect(status().isNoContent());
        jobs.runFor(id);
        assertThat(mail.sentTo(email)).singleElement()
                .satisfies(message -> assertThat(message.getText()).contains("We can't read the deed."));

        application(id).andExpect(jsonPath("$.application.status").value("AWAITING_DOCUMENTS"));
        folder(id).andExpect(jsonPath("$.note").value("We can't read the deed."))
                .andExpect(jsonPath("$.slots[?(@.needed)]").value(hasSize(2)));
        upload(id, "PHOTOS", "photos.png", png());
        resubmit(id)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DOCUMENTS_STILL_MISSING"));
        upload(id, "OWNERSHIP_PROOF", "deed-new.pdf", pdf("readable"));
        resubmit(id).andExpect(status().isNoContent());

        var secondTask = claimTask(id);
        mvc.perform(get("/api/tasks/{id}", secondTask).with(clerk("carol")))
                .andExpect(jsonPath("$.context.previousNote").value("We can't read the deed."));
        download(id, "OWNERSHIP_PROOF", clerk("carol")).andExpect(content().bytes(pdf("readable")));
        decide(secondTask, "\"problems\": []");
        application(id).andExpect(jsonPath("$.application.status").value("IN_REVIEW"));
    }

    /** The reason why the email runs next to the waiting, not before it. */
    @Test
    void aBrokenMailServerDoesNotKeepApplicantsFromSendingDocuments() throws Exception {
        var id = submitWithoutDocuments();
        decide(claimTask(id), requestAll());
        mail.setDown(true);
        jobs.failUntilIncident(id);

        uploadAll(id);
        resubmit(id).andExpect(status().isNoContent());
        application(id).andExpect(jsonPath("$.application.status").value("IN_DOCUMENT_CHECK"));

        // The late email would only confuse the applicant now.
        mail.setDown(false);
        jobs.runFor(id);
        assertThat(mail.sentTo(email)).isEmpty();
    }

    /** The error cancels the whole document check, including an email that is still waiting to be sent. */
    @Test
    void afterTheDeadlineTheApplicationIsRejected() throws Exception {
        var id = submitWithoutDocuments();
        decide(claimTask(id), requestAll());

        jobs.fireTimer(id, "Event_DeadlinePassed");
        jobs.runFor(id);

        assertThat(jobs.isFinished(id)).isTrue();
        assertThat(mail.sentTo(email)).singleElement()
                .satisfies(message -> assertThat(message.getSubject()).contains("was rejected"));
        application(id)
                .andExpect(jsonPath("$.application.status").value("REJECTED_INCOMPLETE"))
                .andExpect(jsonPath("$.timeline[*].type").value(contains(
                        "APPLICATION_SUBMITTED",
                        "IN_DOCUMENT_CHECK",
                        "AWAITING_DOCUMENTS",
                        "REJECTED_INCOMPLETE",
                        "REJECTION_SENT")));
        resubmit(id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOTHING_REQUESTED"));
        upload(id, "PHOTOS", "late.pdf", pdf("late"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("UPLOAD_CLOSED"));
    }

    @Test
    void afterTheLastTryTheApplicationIsRejected() throws Exception {
        var id = submitWithoutDocuments();
        for (int resubmission = 1; resubmission <= 2; resubmission++) {
            decide(claimTask(id), requestAll());
            jobs.runFor(id);
            uploadAll(id);
            resubmit(id);
        }
        var lastTask = claimTask(id);
        mvc.perform(get("/api/tasks/{id}", lastTask).with(clerk("carol")))
                .andExpect(jsonPath("$.context.tryLeft").value(false));

        decide(lastTask, requestAll());

        application(id).andExpect(jsonPath("$.application.status").value("REJECTED_INCOMPLETE"));
    }

    @Test
    void clerksAreRemindedOnceOfAnOverdueCheck() throws Exception {
        var id = submitWithoutDocuments();
        var reference = JsonPath.<String>read(
                application(id).andReturn().getResponse().getContentAsString(), "$.application.reference");
        jobs.fireTimer(id, "Event_CheckOverdue");
        jobs.runFor(id);

        assertThat(mail.sentTo("clerks@paper-trail.example"))
                .filteredOn(message -> message.getSubject().contains(reference))
                .hasSize(1);
        claimTask(id);
    }

    @Test
    void aLateReminderIsNotSent() throws Exception {
        var id = submitWithoutDocuments();
        jobs.fireTimer(id, "Event_CheckOverdue");
        decide(claimTask(id), requestAll());
        var before = mail.sentTo("clerks@paper-trail.example").size();

        jobs.runAllFor(id);

        assertThat(mail.sentTo("clerks@paper-trail.example")).hasSize(before);
        assertThat(mail.sentTo(email)).hasSize(1);
    }

    @Test
    void onlyVerifiedApplicantsCanSubmit() throws Exception {
        var id = draft();

        submit(id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_VERIFIED"));

        application(id).andExpect(jsonPath("$.application.status").value("DRAFT"));
    }

    @Test
    void aDraftCanChangeUntilItIsSubmitted() throws Exception {
        verifyIdentity();
        var id = draft();
        change(id, data().replace("RENOVATION", "EXTENSION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permitType").value("EXTENSION"));
        folder(id).andExpect(jsonPath("$.slots").value(hasSize(4)));
        submit(id);

        change(id, data()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ALREADY_SUBMITTED"));
        mvc.perform(get("/api/applications/mine").with(applicant(alice)))
                .andExpect(jsonPath("$[*].id").value(contains(id)));
    }

    @Test
    void uploadsAreChecked() throws Exception {
        var id = draft();

        upload(id, "PHOTOS", "virus.pdf", "MZ...".getBytes(StandardCharsets.US_ASCII))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FILE_TYPE_NOT_SUPPORTED"));
        upload(id, "SITE_PLAN", "plan.pdf", pdf("plan"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DOCUMENT_NOT_NEEDED"));
    }

    @Test
    void documentsAreOnlyForTheApplicantAndForClerks() throws Exception {
        var id = draft();
        upload(id, "PHOTOS", "Haus ä.pdf", pdf("house"));

        download(id, "PHOTOS", applicant(alice))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("Content-Disposition", containsString("Haus%20%C3%A4.pdf")))
                .andExpect(content().bytes(pdf("house")));
        download(id, "PHOTOS", clerk("carol")).andExpect(status().isOk());
        download(id, "OWNERSHIP_PROOF", applicant(alice)).andExpect(status().isNotFound());
        download(id, "PHOTOS", applicant("bob")).andExpect(status().isNotFound());
        download(id, "PHOTOS", user("ivan", Role.INSPECTOR, "inspectors-north")).andExpect(status().isNotFound());
        mvc.perform(multipart(HttpMethod.PUT, "/api/applications/{id}/documents/PHOTOS", id)
                        .file(new MockMultipartFile("file", "other.pdf", null, pdf("other")))
                        .with(applicant("bob")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/applications/{id}", id).with(applicant("bob"))).andExpect(status().isNotFound());
    }

    @Test
    void aMessageThatNobodyWaitsForIsAConflict() {
        assertThatThrownBy(() ->
                        processes.deliver(ProcessMessage.DOCUMENTS_RESUBMITTED, UUID.randomUUID().toString(), alice))
                .hasMessageContaining("any more");
    }

    // ----

    private void verifyIdentity() throws Exception {
        mvc.perform(put("/api/applicant-profile")
                        .with(applicant(alice))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "%s",
                                  "dateOfBirth": "1988-04-12",
                                  "street": "12 Mill Lane",
                                  "postalCode": "10115",
                                  "city": "Riverton",
                                  "documentType": "PASSPORT",
                                  "documentNumber": "%s"
                                }
                                """.formatted(alice, UUID.randomUUID().toString().substring(0, 18))))
                .andExpect(jsonPath("$.status").value("VERIFIED"));
    }

    private String submitWithoutDocuments() throws Exception {
        verifyIdentity();
        var id = draft();
        submit(id).andExpect(status().isNoContent());
        return id;
    }

    private String draft() throws Exception {
        var response = mvc.perform(post("/api/applications")
                        .with(applicant(alice))
                        .contentType(APPLICATION_JSON)
                        .content(data()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private static String data() {
        return """
                {
                  "permitType": "RENOVATION",
                  "siteAddress": "12 Mill Lane, 10115 Riverton",
                  "region": "NORTH",
                  "description": "New windows for the front of the house.",
                  "estimatedCost": 48000,
                  "heritageZone": false,
                  "floodZone": false
                }
                """;
    }

    private ResultActions change(String id, String data) throws Exception {
        return mvc.perform(put("/api/applications/{id}", id)
                .with(applicant(alice))
                .contentType(APPLICATION_JSON)
                .content(data));
    }

    private ResultActions application(String id) throws Exception {
        return mvc.perform(get("/api/applications/{id}", id).with(applicant(alice))).andExpect(status().isOk());
    }

    private ResultActions folder(String id) throws Exception {
        return mvc.perform(get("/api/applications/{id}/documents", id).with(applicant(alice)))
                .andExpect(status().isOk());
    }

    private ResultActions submit(String id) throws Exception {
        return mvc.perform(post("/api/applications/{id}/submit", id).with(applicant(alice)));
    }

    private ResultActions resubmit(String id) throws Exception {
        return mvc.perform(post("/api/applications/{id}/documents/resubmission", id).with(applicant(alice)));
    }

    private ResultActions upload(String id, String type, String filename, byte[] content) throws Exception {
        return mvc.perform(multipart(HttpMethod.PUT, "/api/applications/{id}/documents/{type}", id, type)
                .file(new MockMultipartFile("file", filename, null, content))
                .with(applicant(alice)));
    }

    private void uploadAll(String id) throws Exception {
        upload(id, "PHOTOS", "photos.pdf", pdf("photos")).andExpect(status().isNoContent());
        upload(id, "OWNERSHIP_PROOF", "deed.pdf", pdf("deed")).andExpect(status().isNoContent());
    }

    private ResultActions download(String id, String type, RequestPostProcessor user) throws Exception {
        return mvc.perform(get("/api/applications/{id}/documents/{type}/content", id, type).with(user));
    }

    private String claimTask(String id) throws Exception {
        var reference = JsonPath.<String>read(
                application(id).andReturn().getResponse().getContentAsString(), "$.application.reference");
        var page = mvc.perform(get("/api/tasks").param("scope", "GROUPS").param("size", "100").with(clerk("carol")))
                .andReturn().getResponse().getContentAsString();
        var taskId = JsonPath.<List<String>>read(page, "$.items[?(@.reference == '%s')].id".formatted(reference))
                .getFirst();
        mvc.perform(post("/api/tasks/{id}/claim", taskId).with(clerk("carol"))).andExpect(status().isNoContent());
        return taskId;
    }

    private static String requestAll() {
        return "\"problems\": [\"PHOTOS\", \"OWNERSHIP_PROOF\"], \"note\": \"Please send both documents.\"";
    }

    private ResultActions decide(String taskId, String decision) throws Exception {
        return mvc.perform(post("/api/tasks/{id}/completion", taskId)
                .with(clerk("carol"))
                .contentType(APPLICATION_JSON)
                .content("{\"formKey\": \"pt:verify-documents\", %s}".formatted(decision)));
    }

    private static byte[] pdf(String text) {
        return ("%PDF-1.7 " + text).getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] png() {
        return new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1};
    }
}
