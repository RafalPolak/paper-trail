package io.papertrail.support;

import static io.papertrail.support.TestUsers.applicant;
import static io.papertrail.support.TestUsers.clerk;
import static io.papertrail.support.TestUsers.user;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.papertrail.identity.Role;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Steps that people take with a permit application, through the public API. */
public abstract class PermitJourney {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected TestJobs jobs;

    @Autowired
    protected TestMail mail;

    protected static final RequestPostProcessor ETHAN = user("ethan", Role.DEPT_REVIEWER, "dept-environment");
    protected static final RequestPostProcessor FIONA = user("fiona", Role.DEPT_REVIEWER, "dept-fire");
    protected static final RequestPostProcessor IVAN = user("ivan", Role.INSPECTOR, "inspectors-north");
    protected static final RequestPostProcessor OSCAR = user("oscar", Role.CASE_OFFICER, "case-officers");
    protected static final RequestPostProcessor SAM = user("sam", Role.SUPERVISOR, "supervisors");

    /** Every test has its own applicant, so tests don't see each other's data. */
    protected final String alice = "alice-" + UUID.randomUUID();

    protected final String email = alice + "@paper-trail.example";

    @AfterEach
    void repairMailServer() {
        mail.setDown(false);
    }

    protected void verifyIdentity() throws Exception {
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

    protected String submitWithoutDocuments() throws Exception {
        verifyIdentity();
        var id = draft();
        submitAndPay(id);
        return id;
    }

    /** The email about the fee is sent and forgotten, so tests only see what comes next. */
    protected void submitAndPay(String id) throws Exception {
        submit(id).andExpect(status().isNoContent());
        jobs.runFor(id);
        mail.forget(email);
        pay(id).andExpect(status().isNoContent());
    }

    /** Waiting for a decision. A simple project needs neither reviews nor an inspection. */
    protected String readyToDecide() throws Exception {
        verifyIdentity();
        var id = draft();
        uploadAll(id);
        submitAndPay(id);
        decide(claimTask(id), "\"problems\": []").andExpect(status().isNoContent());
        application(id).andExpect(jsonPath("$.application.status").value("AWAITING_DECISION"));
        return id;
    }

    protected String draft() throws Exception {
        return draft(data());
    }

    protected String draft(String data) throws Exception {
        var response = mvc.perform(post("/api/applications")
                        .with(applicant(alice))
                        .contentType(APPLICATION_JSON)
                        .content(data))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    protected static String data() {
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

    protected ResultActions change(String id, String data) throws Exception {
        return mvc.perform(put("/api/applications/{id}", id)
                .with(applicant(alice))
                .contentType(APPLICATION_JSON)
                .content(data));
    }

    protected ResultActions application(String id) throws Exception {
        return mvc.perform(get("/api/applications/{id}", id).with(applicant(alice))).andExpect(status().isOk());
    }

    protected ResultActions folder(String id) throws Exception {
        return mvc.perform(get("/api/applications/{id}/documents", id).with(applicant(alice)))
                .andExpect(status().isOk());
    }

    protected ResultActions submit(String id) throws Exception {
        return mvc.perform(post("/api/applications/{id}/submit", id).with(applicant(alice)));
    }

    protected ResultActions pay(String id) throws Exception {
        return mvc.perform(post("/api/applications/{id}/payment", id).with(applicant(alice)));
    }

    protected ResultActions withdraw(String id) throws Exception {
        return mvc.perform(post("/api/applications/{id}/withdrawal", id).with(applicant(alice)));
    }

    protected ResultActions resubmit(String id) throws Exception {
        return mvc.perform(post("/api/applications/{id}/documents/resubmission", id).with(applicant(alice)));
    }

    protected ResultActions upload(String id, String type, String filename, byte[] content) throws Exception {
        return mvc.perform(multipart(HttpMethod.PUT, "/api/applications/{id}/documents/{type}", id, type)
                .file(new MockMultipartFile("file", filename, null, content))
                .with(applicant(alice)));
    }

    protected void uploadAll(String id) throws Exception {
        upload(id, "PHOTOS", "photos.pdf", pdf("photos")).andExpect(status().isNoContent());
        upload(id, "OWNERSHIP_PROOF", "deed.pdf", pdf("deed")).andExpect(status().isNoContent());
    }

    protected ResultActions download(String id, String type, RequestPostProcessor user) throws Exception {
        return mvc.perform(get("/api/applications/{id}/documents/{type}/content", id, type).with(user));
    }

    protected String claimTask(String id) throws Exception {
        return claimTask(id, clerk("carol"));
    }

    protected String claimTask(String id, RequestPostProcessor user) throws Exception {
        var taskId = findTasks(id, "GROUPS", user).getFirst();
        mvc.perform(post("/api/tasks/{id}/claim", taskId).with(user)).andExpect(status().isNoContent());
        return taskId;
    }

    protected ResultActions release(String taskId, RequestPostProcessor user) throws Exception {
        return mvc.perform(delete("/api/tasks/{id}/claim", taskId).with(user));
    }

    /** IDs of the tasks about this application in someone's inbox. */
    protected List<String> findTasks(String id, String scope, RequestPostProcessor user) throws Exception {
        var reference = JsonPath.<String>read(
                application(id).andReturn().getResponse().getContentAsString(), "$.application.reference");
        var page = mvc.perform(get("/api/tasks").param("scope", scope).param("size", "100").with(user))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(page, "$.items[?(@.reference == '%s')].id".formatted(reference));
    }

    protected static String requestAll() {
        return "\"problems\": [\"PHOTOS\", \"OWNERSHIP_PROOF\"], \"note\": \"Please send both documents.\"";
    }

    protected ResultActions decide(String taskId, String decision) throws Exception {
        return complete(taskId, clerk("carol"), "verify-documents", decision);
    }

    protected ResultActions openTask(String taskId, RequestPostProcessor user) throws Exception {
        return mvc.perform(get("/api/tasks/{id}", taskId).with(user)).andExpect(status().isOk());
    }

    protected ResultActions review(String id, RequestPostProcessor reviewer, String recommendation) throws Exception {
        return complete(claimTask(id, reviewer), reviewer, "departmental-review", """
                "recommendation": "%s", "comments": "We looked at the plans."
                """.formatted(recommendation));
    }

    protected ResultActions complete(String taskId, RequestPostProcessor user, String form, String fields)
            throws Exception {
        return mvc.perform(post("/api/tasks/{id}/completion", taskId)
                .with(user)
                .contentType(APPLICATION_JSON)
                .content("{\"formKey\": \"pt:%s\", %s}".formatted(form, fields)));
    }

    protected static byte[] pdf(String text) {
        return ("%PDF-1.7 " + text).getBytes(StandardCharsets.US_ASCII);
    }

    protected static byte[] png() {
        return new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1};
    }
}
