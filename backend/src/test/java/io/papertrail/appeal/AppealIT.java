package io.papertrail.appeal;

import static io.papertrail.support.TestUsers.applicant;
import static io.papertrail.support.TestUsers.clerk;
import static io.papertrail.support.TestUsers.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.papertrail.identity.Role;
import io.papertrail.support.IntegrationTest;
import io.papertrail.support.PermitJourney;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** P6, called by P5 after a rejection, through the public API and a real database. */
@IntegrationTest
class AppealIT extends PermitJourney {

    private static final String REJECTION = "The windows are too big.";
    private static final RequestPostProcessor CHARLES = user("charles", Role.APPEALS_CHAIR, "appeals-chair");

    @Test
    void twoVotesAreEnoughToOverruleTheOffice() throws Exception {
        var id = readyToDecide();
        reject(id, OSCAR);
        application(id)
                .andExpect(jsonPath("$.application.status").value("REJECTED"))
                .andExpect(jsonPath("$.appealUntil").isNotEmpty());
        jobs.runFor(id);
        assertThat(mail.sentTo(email)).singleElement()
                .satisfies(message -> assertThat(message.getText()).contains(REJECTION).contains("You can do that until"));

        appeal(id).andExpect(status().isNoContent());
        application(id)
                .andExpect(jsonPath("$.application.status").value("IN_APPEAL"))
                .andExpect(jsonPath("$.decisionReason").value(REJECTION))
                .andExpect(jsonPath("$.appealUntil").doesNotExist());
        appeal(id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_APPEALABLE"));
        var check = claimTask(id);
        openTask(check, clerk("carol"))
                .andExpect(jsonPath("$.context.grounds").value("They are smaller than you think."))
                .andExpect(jsonPath("$.context.rejectionReason").value(REJECTION))
                .andExpect(jsonPath("$.context.filedAt").isNotEmpty())
                .andExpect(jsonPath("$.context.rejectedAt").isNotEmpty());
        admit(check);

        var panel = panelOf(id);
        assertThat(panel).hasSize(3);
        openTask(voteTask(id, panel.get(0)), member(panel.get(0)))
                .andExpect(jsonPath("$.releasable").value(false))
                .andExpect(jsonPath("$.context.grounds").value("They are smaller than you think."));
        vote(id, panel.get(0), "UPHOLD").andExpect(status().isNoContent());
        appeals(id, member(panel.get(1))).andExpect(jsonPath("$[0].votes").isEmpty());
        vote(id, panel.get(1), "UPHOLD").andExpect(status().isNoContent());

        assertThat(findTasks(id, "MINE", member(panel.get(2)))).as("the third vote").isEmpty();
        application(id)
                .andExpect(jsonPath("$.application.status").value("APPROVED"))
                .andExpect(jsonPath("$.permit.number").isNotEmpty())
                .andExpect(jsonPath("$.decisionReason").doesNotExist())
                .andExpect(jsonPath("$.timeline[*].type").value(hasItems("APPEAL_FILED", "APPEAL_UPHELD", "APPROVED")))
                .andExpect(jsonPath("$.timeline[*].type").value(not(hasItems("VOTE_CAST"))));
        appeals(id, applicant(alice))
                .andExpect(jsonPath("$[0].outcome").value("UPHELD"))
                .andExpect(jsonPath("$[0].reasons").value(hasSize(2)))
                .andExpect(jsonPath("$[0].votes").isEmpty());
        appeals(id, OSCAR)
                .andExpect(jsonPath("$[0].votes[*].member").value(contains(panel.get(0), panel.get(1))));
    }

    @Test
    void anInadmissibleAppealEndsWithAReason() throws Exception {
        var id = appealed();
        var check = claimTask(id);
        complete(check, clerk("carol"), "appeal-admissibility", "\"admissible\": false")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REASON_MISSING"));

        complete(check, clerk("carol"), "appeal-admissibility", """
                "admissible": false, "reason": "You wrote about another house."
                """).andExpect(status().isNoContent());
        jobs.runFor(id);

        assertThat(jobs.isFinished(id)).isTrue();
        assertThat(mail.sentTo(email)).singleElement()
                .satisfies(message -> assertThat(message.getText()).contains("You wrote about another house."));
        application(id).andExpect(jsonPath("$.application.status").value("REJECTED_FINAL"));
        appeals(id, applicant(alice))
                .andExpect(jsonPath("$[0].outcome").value("INADMISSIBLE"))
                .andExpect(jsonPath("$[0].decidedAt").isNotEmpty())
                .andExpect(jsonPath("$[0].reasons").value(contains("You wrote about another house.")));
        appeal(id).andExpect(status().isConflict());
    }

    @Test
    void aSplitPanelSendsTheCaseBackAndTheNextDecisionIsFinal() throws Exception {
        var id = appealed();
        admit(claimTask(id));
        var panel = panelOf(id);

        vote(id, panel.get(0), "UPHOLD");
        vote(id, panel.get(1), "DISMISS");
        vote(id, panel.get(2), "REMAND").andExpect(status().isNoContent());

        application(id)
                .andExpect(jsonPath("$.application.status").value("AWAITING_DECISION"))
                .andExpect(jsonPath("$.decisionReason").doesNotExist());
        jobs.runFor(id);
        assertThat(mail.sentTo(email)).singleElement().satisfies(message -> assertThat(message.getText())
                .contains("decides again")
                .contains("Reason of " + panel.get(0), "Reason of " + panel.get(1), "Reason of " + panel.get(2)));
        mail.forget(email);

        reject(id, OSCAR);
        jobs.runFor(id);

        assertThat(jobs.isFinished(id)).isTrue();
        assertThat(mail.sentTo(email)).singleElement()
                .satisfies(message -> assertThat(message.getText()).contains("we decided again").contains(REJECTION));
        application(id)
                .andExpect(jsonPath("$.application.status").value("REJECTED_FINAL"))
                .andExpect(jsonPath("$.decisionReason").value(REJECTION))
                .andExpect(jsonPath("$.appealUntil").doesNotExist());
    }

    @Test
    void whoIsOutvotedDoesNotExplainTheDecision() throws Exception {
        var id = appealed();
        admit(claimTask(id));
        var panel = panelOf(id);

        vote(id, panel.get(0), "DISMISS");
        vote(id, panel.get(1), "UPHOLD");
        vote(id, panel.get(2), "DISMISS");
        jobs.runFor(id);

        assertThat(mail.sentTo(email)).singleElement().satisfies(message -> assertThat(message.getText())
                .contains("Reason of " + panel.get(0), "Reason of " + panel.get(2))
                .doesNotContain("Reason of " + panel.get(1)));
        application(id).andExpect(jsonPath("$.application.status").value("REJECTED_FINAL"));
        appeals(id, OSCAR).andExpect(jsonPath("$[0].votes").value(hasSize(3)));
    }

    @Test
    void theChairDecidesWhenVotesAreMissing() throws Exception {
        var id = appealed();
        admit(claimTask(id));
        var panel = panelOf(id);
        vote(id, panel.get(0), "DISMISS");

        jobs.fireTimer(id, "Event_VotingOverdue");

        assertThat(findTasks(id, "MINE", member(panel.get(1)))).isEmpty();
        var taskId = claimTask(id, CHARLES);
        openTask(taskId, CHARLES).andExpect(jsonPath("$.context.votes[*].member").value(contains(panel.get(0))));
        complete(taskId, CHARLES, "chair-decision", """
                "vote": "UPHOLD", "reason": "The plans convinced me."
                """).andExpect(status().isNoContent());

        application(id).andExpect(jsonPath("$.application.status").value("APPROVED"));
        appeals(id, applicant(alice)).andExpect(jsonPath("$[0].reasons").value(contains("The plans convinced me.")));
    }

    @Test
    void aWithdrawnAppealStopsTheVote() throws Exception {
        var id = appealed();
        admit(claimTask(id));
        var panel = panelOf(id);

        withdrawAppeal(id).andExpect(status().isNoContent());

        assertThat(findTasks(id, "MINE", member(panel.get(0)))).isEmpty();
        application(id)
                .andExpect(jsonPath("$.application.status").value("REJECTED_FINAL"))
                .andExpect(jsonPath("$.timeline[*].type").value(hasItems("APPEAL_WITHDRAWN")));
        jobs.runFor(id);
        assertThat(jobs.isFinished(id)).isTrue();
        assertThat(mail.sentTo(email)).singleElement()
                .satisfies(message -> assertThat(message.getText()).contains("you withdrew your appeal"));
        withdrawAppeal(id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NO_OPEN_APPEAL"));
    }

    @Test
    void afterTheDeadlineTheRejectionIsFinal() throws Exception {
        var id = rejected();

        jobs.fireTimer(id, "Event_AppealWindowClosed");
        jobs.runFor(id);

        assertThat(jobs.isFinished(id)).isTrue();
        assertThat(mail.sentTo(email)).as("the applicant knew the deadline").isEmpty();
        application(id).andExpect(jsonPath("$.application.status").value("REJECTED_FINAL"));
        appeal(id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_APPEALABLE"));
        appeals(id, applicant(alice)).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void nobodyJudgesTheirOwnDecision() throws Exception {
        var id = readyToDecide();
        reject(id, user("paula", Role.CASE_OFFICER, "case-officers"));
        jobs.runFor(id);
        appeal(id);

        admit(claimTask(id));

        assertThat(panelOf(id)).containsExactlyInAnyOrder("peter", "petra", "quinn");
    }

    /** One of the two may have to repeat, but together they are always a majority. */
    @Test
    void twoVotesAtTheSameMomentBothCount() throws Exception {
        var id = appealed();
        admit(claimTask(id));
        var panel = panelOf(id);
        List<Callable<ResultActions>> votes = List.of(
                () -> vote(id, panel.get(0), "UPHOLD"), () -> vote(id, panel.get(1), "UPHOLD"));

        try (var people = Executors.newFixedThreadPool(2)) {
            for (var vote : people.invokeAll(votes)) {
                vote.get().andExpect(status().isNoContent());
            }
        }

        application(id).andExpect(jsonPath("$.application.status").value("APPROVED"));
    }

    @Test
    void aLateLetterAboutTheRejectionIsNotSent() throws Exception {
        var id = readyToDecide();
        reject(id, OSCAR);
        appeal(id).andExpect(status().isNoContent());

        jobs.runFor(id);

        assertThat(mail.sentTo(email)).isEmpty();
    }

    @Test
    void appealsAreOnlyForTheApplicantAndForCaseStaff() throws Exception {
        var id = rejected();
        mvc.perform(post("/api/applications/{id}/appeals", id)
                        .with(applicant("bob"))
                        .contentType(APPLICATION_JSON)
                        .content(grounds()))
                .andExpect(status().isNotFound());
        appeal(id);

        appeals(id, applicant("bob")).andExpect(status().isNotFound());
        appeals(id, IVAN).andExpect(status().isForbidden());
        appeals(id, SAM).andExpect(status().isOk());
        mvc.perform(post("/api/applications/{id}/appeals/withdrawal", id).with(applicant("bob")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/cases/{id}", id).with(member("paula"))).andExpect(status().isOk());
    }

    private void reject(String id, RequestPostProcessor officer) throws Exception {
        complete(claimTask(id, officer), officer, "decide-application", "\"approved\": false, \"reason\": \"%s\""
                .formatted(REJECTION)).andExpect(status().isNoContent());
    }

    /** Rejected, and the letter about it is sent and forgotten. */
    private String rejected() throws Exception {
        var id = readyToDecide();
        reject(id, OSCAR);
        jobs.runFor(id);
        mail.forget(email);
        return id;
    }

    private String appealed() throws Exception {
        var id = rejected();
        appeal(id).andExpect(status().isNoContent());
        return id;
    }

    private static String grounds() {
        return "{\"grounds\": \"They are smaller than you think.\"}";
    }

    private ResultActions appeal(String id) throws Exception {
        return mvc.perform(post("/api/applications/{id}/appeals", id)
                .with(applicant(alice))
                .contentType(APPLICATION_JSON)
                .content(grounds()));
    }

    private ResultActions withdrawAppeal(String id) throws Exception {
        return mvc.perform(post("/api/applications/{id}/appeals/withdrawal", id).with(applicant(alice)));
    }

    private ResultActions appeals(String id, RequestPostProcessor user) throws Exception {
        return mvc.perform(get("/api/applications/{id}/appeals", id).with(user));
    }

    private void admit(String taskId) throws Exception {
        complete(taskId, clerk("carol"), "appeal-admissibility", "\"admissible\": true")
                .andExpect(status().isNoContent());
    }

    private static RequestPostProcessor member(String username) {
        return user(username, Role.APPEALS_BOARD, "appeals-board");
    }

    private List<String> panelOf(String id) throws Exception {
        var panel = new ArrayList<String>();
        for (var username : List.of("paula", "peter", "petra", "quinn")) {
            if (!findTasks(id, "MINE", member(username)).isEmpty()) {
                panel.add(username);
            }
        }
        return panel;
    }

    private String voteTask(String id, String username) throws Exception {
        return findTasks(id, "MINE", member(username)).getFirst();
    }

    private ResultActions vote(String id, String username, String vote) throws Exception {
        return complete(voteTask(id, username), member(username), "panel-vote", """
                "vote": "%s", "reason": "Reason of %s"
                """.formatted(vote, username));
    }
}
