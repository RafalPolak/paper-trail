package io.papertrail.inspection;

import static io.papertrail.support.TestUsers.applicant;
import static io.papertrail.support.TestUsers.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.papertrail.identity.Role;
import io.papertrail.support.IntegrationTest;
import io.papertrail.support.PermitJourney;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** P4, called by P5, through the public API and a real database. */
@IntegrationTest
class InspectionIT extends PermitJourney {

    private static final RequestPostProcessor IRENE = user("irene", Role.INSPECTOR, "inspectors-south");
    private static final RequestPostProcessor ERIN = user("erin", Role.ENGINEER, "engineers");

    @Test
    void anInspectorSchedulesVisitsAndPassesTheSite() throws Exception {
        var id = readyForInspection();
        var taskId = claimTask(id, IVAN);
        openTask(taskId, IVAN)
                .andExpect(jsonPath("$.task.highPriority").value(false))
                .andExpect(jsonPath("$.releasable").value(true))
                .andExpect(jsonPath("$.context.visits").isEmpty());
        schedule(taskId, IVAN, Duration.ofHours(-1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VISIT_IN_THE_PAST"));
        schedule(taskId, IVAN, Duration.ofHours(1)).andExpect(status().isNoContent());
        jobs.runFor(id);
        assertThat(mail.sentTo(email)).singleElement()
                .satisfies(message -> assertThat(message.getText()).contains("an inspector comes to 12 Mill Lane"));

        jobs.fireTimer(id, "Event_VisitTime");
        var visitTask = findTasks(id, "MINE", IVAN).getFirst();
        openTask(visitTask, IVAN)
                .andExpect(jsonPath("$.context.visitAt").isNotEmpty())
                .andExpect(jsonPath("$.releasable").value(false));
        mvc.perform(delete("/api/tasks/{id}/claim", visitTask).with(IVAN))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TASK_IS_PERSONAL"));
        record(visitTask, "PASS", "Everything is in order.", false, false).andExpect(status().isNoContent());

        application(id)
                .andExpect(jsonPath("$.application.status").value("IN_REVIEW"))
                .andExpect(jsonPath("$.timeline[*].type").value(contains(
                        "APPLICATION_SUBMITTED",
                        "AWAITING_PAYMENT",
                        "FEE_PAID",
                        "IN_DOCUMENT_CHECK",
                        "IN_REVIEW",
                        "AWAITING_INSPECTION",
                        "VISIT_SCHEDULED",
                        "VISIT_RECORDED",
                        "INSPECTION_FINISHED")));
        visits(id, applicant(alice))
                .andExpect(jsonPath("$[0].outcome").value("PASS"))
                .andExpect(jsonPath("$[0].report").value("Everything is in order."));

        // The environment department was busy all the time.
        openTask(findTasks(id, "GROUPS", ETHAN).getFirst(), ETHAN)
                .andExpect(jsonPath("$.context.department").value("ENVIRONMENT"));
        review(id, ETHAN, "APPROVE").andExpect(status().isNoContent());
        application(id).andExpect(jsonPath("$.application.status").value("AWAITING_DECISION"));
    }

    @Test
    void theApplicantRepairsAndTheInspectorComesAgain() throws Exception {
        var id = visited();
        record(findTasks(id, "MINE", IVAN).getFirst(), "REMEDIABLE", "The railing is loose.", false, false);
        jobs.runFor(id);
        assertThat(mail.sentTo(email)).last()
                .satisfies(message -> assertThat(message.getText()).contains("The railing is loose."));
        application(id).andExpect(jsonPath("$.application.status").value("AWAITING_REMEDIATION"));

        reportRepairs(id).andExpect(status().isNoContent());

        application(id).andExpect(jsonPath("$.application.status").value("AWAITING_INSPECTION"));
        reportRepairs(id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOTHING_TO_REPAIR"));
        var secondTask = claimTask(id, IVAN);
        openTask(secondTask, IVAN)
                .andExpect(jsonPath("$.context.visits").value(hasSize(1)))
                .andExpect(jsonPath("$.context.visits[0].report").value("The railing is loose."));
        schedule(secondTask, IVAN, Duration.ofDays(1));
        jobs.fireTimer(id, "Event_VisitTime");
        var visitTask = findTasks(id, "MINE", IVAN).getFirst();
        openTask(visitTask, IVAN).andExpect(jsonPath("$.context.visits").value(hasSize(1)));
        record(visitTask, "PASS", "The railing is fixed.", false, false);

        application(id).andExpect(jsonPath("$.application.status").value("IN_REVIEW"));
        visits(id, applicant(alice)).andExpect(jsonPath("$[*].outcome").value(contains("REMEDIABLE", "PASS")));
    }

    @Test
    void anEngineerOverrulesTheInspectorAndTheFireDepartmentIsWarned() throws Exception {
        var id = visited();
        var visitTask = findTasks(id, "MINE", IVAN).getFirst();
        record(visitTask, "PASS", "Cracks and a gas smell.", true, true)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("HAZARD_CANNOT_PASS"));
        record(visitTask, "REMEDIABLE", "Cracks and a gas smell.", true, true).andExpect(status().isNoContent());

        mail.setDown(true);
        jobs.failUntilIncident(id);
        var reviewTask = claimTask(id, ERIN);
        openTask(reviewTask, ERIN).andExpect(jsonPath("$.context.report").value("Cracks and a gas smell."));
        complete(reviewTask, ERIN, "structural-review", """
                "safe": false, "assessment": "The wall is about to collapse."
                """).andExpect(status().isNoContent());
        application(id).andExpect(jsonPath("$.application.status").value("AWAITING_INSPECTION"));

        mail.setDown(false);
        jobs.runFor(id);
        assertThat(mail.sentTo("fire-department@paper-trail.example"))
                .anySatisfy(message -> assertThat(message.getText()).contains("Cracks and a gas smell."));
        application(id).andExpect(jsonPath("$.application.status").value("IN_REVIEW"));
        visits(id, applicant(alice))
                .andExpect(jsonPath("$[0].outcome").value("FAIL"))
                .andExpect(jsonPath("$[0].assessment").value("The wall is about to collapse."));
    }

    @Test
    void aLateInspectionIsReportedOnceAndThenReassigned() throws Exception {
        var id = readyForInspection();
        jobs.fireTimer(id, "Event_ScheduleLate");
        jobs.runFor(id);
        assertThat(mail.sentTo(email)).singleElement()
                .satisfies(message -> assertThat(message.getSubject()).contains("takes longer"));

        jobs.fireTimer(id, "Event_ScheduleDeadline");
        assertThat(findTasks(id, "GROUPS", IVAN)).isEmpty();
        var reassignTask = claimTask(id, SAM);
        openTask(reassignTask, SAM).andExpect(jsonPath("$.context.data.region").value("NORTH"));
        complete(reassignTask, SAM, "reassign-inspection", "\"team\": \"SOUTH\"").andExpect(status().isNoContent());

        assertThat(findTasks(id, "GROUPS", IVAN)).isEmpty();
        assertThat(findTasks(id, "GROUPS", IRENE)).hasSize(1);
        application(id).andExpect(jsonPath("$.timeline[*].type").value(hasItems("INSPECTION_REASSIGNED")));
    }

    /** After the repairs, the applicant waits a second time. They want to know about that delay as well. */
    @Test
    void everyWaitForAnInspectorIsReportedOnItsOwn() throws Exception {
        var id = readyForInspection();
        jobs.fireTimer(id, "Event_ScheduleLate");
        jobs.runFor(id);
        schedule(claimTask(id, IVAN), IVAN, Duration.ofHours(1));
        jobs.runFor(id);
        jobs.fireTimer(id, "Event_VisitTime");
        record(findTasks(id, "MINE", IVAN).getFirst(), "REMEDIABLE", "The railing is loose.", false, false);
        jobs.runFor(id);
        reportRepairs(id).andExpect(status().isNoContent());
        mail.forget(email);

        jobs.fireTimer(id, "Event_ScheduleLate");
        jobs.runFor(id);

        assertThat(mail.sentTo(email)).singleElement()
                .satisfies(message -> assertThat(message.getSubject()).contains("takes longer"));
    }

    @Test
    void emailsThatComeTooLateAreNotSent() throws Exception {
        var id = readyForInspection();
        jobs.fireTimer(id, "Event_ScheduleLate");
        schedule(claimTask(id, IVAN), IVAN, Duration.ofHours(1));
        jobs.fireTimer(id, "Event_VisitTime");
        record(findTasks(id, "MINE", IVAN).getFirst(), "REMEDIABLE", "The railing is loose.", false, false);
        reportRepairs(id);

        // The visit is over and the repairs are done. Only the notice about the delay still makes sense.
        jobs.runAllFor(id);

        assertThat(mail.sentTo(email)).singleElement()
                .satisfies(message -> assertThat(message.getSubject()).contains("takes longer"));
    }

    @Test
    void aDelayNoticeIsDroppedWhenTheApplicantHasToAct() throws Exception {
        var id = readyForInspection();
        jobs.fireTimer(id, "Event_ScheduleLate");
        schedule(claimTask(id, IVAN), IVAN, Duration.ofHours(1));
        jobs.fireTimer(id, "Event_VisitTime");
        record(findTasks(id, "MINE", IVAN).getFirst(), "REMEDIABLE", "The railing is loose.", false, false);

        jobs.runAllFor(id);

        assertThat(mail.sentTo(email)).singleElement()
                .satisfies(message -> assertThat(message.getSubject()).contains("has to be repaired"));
    }

    @Test
    void visitsAreOnlyForTheApplicantAndForCaseStaff() throws Exception {
        var id = readyForInspection();

        visits(id, applicant("bob")).andExpect(status().isNotFound());
        mvc.perform(post("/api/applications/{id}/remediation-completed", id).with(applicant("bob")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value(containsString("couldn't find")));
        visits(id, IVAN).andExpect(status().isForbidden());
        visits(id, OSCAR).andExpect(status().isOk());
        visits(draft(), OSCAR).andExpect(status().isNotFound());
    }

    private String readyForInspection() throws Exception {
        verifyIdentity();
        var id = draft(data().replace("\"floodZone\": false", "\"floodZone\": true"));
        uploadAll(id);
        submitAndPay(id);
        decide(claimTask(id), "\"problems\": []").andExpect(status().isNoContent());
        application(id).andExpect(jsonPath("$.application.status").value("AWAITING_INSPECTION"));
        return id;
    }

    /** Scheduled by Ivan, announced, and now it is time. */
    private String visited() throws Exception {
        var id = readyForInspection();
        schedule(claimTask(id, IVAN), IVAN, Duration.ofHours(1)).andExpect(status().isNoContent());
        jobs.runFor(id);
        jobs.fireTimer(id, "Event_VisitTime");
        return id;
    }

    private ResultActions schedule(String taskId, RequestPostProcessor inspector, Duration fromNow) throws Exception {
        return complete(
                taskId, inspector, "schedule-inspection", "\"visitAt\": \"%s\"".formatted(Instant.now().plus(fromNow)));
    }

    private ResultActions record(
            String taskId, String outcome, String report, boolean structuralConcern, boolean safetyHazard)
            throws Exception {
        return complete(taskId, IVAN, "record-inspection", """
                "outcome": "%s", "report": "%s", "structuralConcern": %s, "safetyHazard": %s
                """.formatted(outcome, report, structuralConcern, safetyHazard));
    }

    private ResultActions reportRepairs(String id) throws Exception {
        return mvc.perform(post("/api/applications/{id}/remediation-completed", id).with(applicant(alice)));
    }

    private ResultActions visits(String id, RequestPostProcessor user) throws Exception {
        return mvc.perform(get("/api/applications/{id}/visits", id).with(user));
    }
}
