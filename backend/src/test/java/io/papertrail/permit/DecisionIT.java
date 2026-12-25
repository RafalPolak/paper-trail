package io.papertrail.permit;

import static io.papertrail.support.TestUsers.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.papertrail.identity.Role;
import io.papertrail.support.IntegrationTest;
import io.papertrail.support.PermitJourney;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** The end of P5: decision, second signature and permit, through the public API and a real database. */
@IntegrationTest
class DecisionIT extends PermitJourney {

    /** Is a case officer and a supervisor at the same time. */
    private static final RequestPostProcessor MAX =
            user("max", Role.CASE_OFFICER, "case-officers", "supervisors");

    @Test
    void anApprovalLeadsToAPermit() throws Exception {
        var id = readyToDecide();
        var taskId = claimTask(id, OSCAR);
        openTask(taskId, OSCAR)
                .andExpect(jsonPath("$.context.applicationId").value(id))
                .andExpect(jsonPath("$.context.riskLevel").value("LOW"))
                .andExpect(jsonPath("$.context.approvalNeedsSignature").value(false));

        complete(taskId, OSCAR, "decide-application", "\"approved\": true").andExpect(status().isNoContent());

        var details = application(id)
                .andExpect(jsonPath("$.application.status").value("APPROVED"))
                .andExpect(jsonPath("$.withdrawable").value(false))
                .andExpect(jsonPath("$.permit.number").value(startsWith("BP-")))
                .andExpect(jsonPath("$.timeline[*].type").value(hasItems("APPROVED")))
                .andReturn().getResponse().getContentAsString();
        var issuedOn = LocalDate.parse(JsonPath.<String>read(details, "$.permit.issuedOn"));
        assertThat(JsonPath.<String>read(details, "$.permit.expiresOn")).isEqualTo(issuedOn.plusYears(3).toString());

        jobs.runFor(id);
        assertThat(jobs.isFinished(id)).isTrue();
        assertThat(mail.sentTo(email)).singleElement().satisfies(message -> assertThat(message.getText())
                .contains(JsonPath.<String>read(details, "$.permit.number"))
                .contains(String.valueOf(issuedOn.plusYears(3).getYear())));
    }

    @Test
    void aRejectionExplainsItself() throws Exception {
        var id = readyToDecide();
        var taskId = claimTask(id, OSCAR);
        complete(taskId, OSCAR, "decide-application", "\"approved\": false")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REASON_MISSING"));

        complete(taskId, OSCAR, "decide-application", "\"approved\": false, \"reason\": \"The windows are too big.\"")
                .andExpect(status().isNoContent());
        jobs.runFor(id);

        assertThat(jobs.isFinished(id)).isTrue();
        assertThat(mail.sentTo(email)).singleElement()
                .satisfies(message -> assertThat(message.getText()).contains("The windows are too big."));
        application(id)
                .andExpect(jsonPath("$.application.status").value("REJECTED"))
                .andExpect(jsonPath("$.decisionReason").value("The windows are too big."))
                .andExpect(jsonPath("$.permit").doesNotExist());
    }

    @Test
    void someoneElseSignsARiskyApprovalAndTheApplicantOnlySeesTheResult() throws Exception {
        var id = riskyAndReadyToDecide();
        var decision = claimTask(id, MAX);
        openTask(decision, MAX).andExpect(jsonPath("$.context.approvalNeedsSignature").value(true));
        complete(decision, MAX, "decide-application", "\"approved\": true, \"reason\": \"Solid plans, go ahead.\"")
                .andExpect(status().isNoContent());

        application(id)
                .andExpect(jsonPath("$.application.status").value("AWAITING_DECISION"))
                .andExpect(jsonPath("$.decisionReason").doesNotExist())
                .andExpect(jsonPath("$.timeline[*].type").value(not(hasItems("DECISION_MADE"))));
        var signature = claimTask(id, MAX);
        complete(signature, MAX, "supervisor-signoff", "\"approved\": true")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SIGNER_DECIDED"));
        release(signature, MAX).andExpect(status().isNoContent());

        claimTask(id, SAM);
        openTask(signature, SAM)
                .andExpect(jsonPath("$.context.decidedBy").value("max"))
                .andExpect(jsonPath("$.context.reason").value("Solid plans, go ahead."));
        complete(signature, SAM, "supervisor-signoff", "\"approved\": true").andExpect(status().isNoContent());

        application(id)
                .andExpect(jsonPath("$.application.status").value("APPROVED"))
                .andExpect(jsonPath("$.decisionReason").value("Solid plans, go ahead."));
    }

    @Test
    void withoutTheSecondSignatureThereIsNoPermit() throws Exception {
        var id = riskyAndReadyToDecide();
        complete(claimTask(id, OSCAR), OSCAR, "decide-application", "\"approved\": true");

        complete(claimTask(id, SAM), SAM, "supervisor-signoff", """
                "approved": false, "reason": "The costs are far too low."
                """).andExpect(status().isNoContent());

        application(id)
                .andExpect(jsonPath("$.application.status").value("REJECTED"))
                .andExpect(jsonPath("$.decisionReason").value("The costs are far too low."))
                .andExpect(jsonPath("$.permit").doesNotExist());
    }

    /** Expensive, so the fire department reviews it and an inspector visits the site. */
    private String riskyAndReadyToDecide() throws Exception {
        verifyIdentity();
        var id = draft(data().replace("48000", "300000"));
        uploadAll(id);
        submitAndPay(id);
        decide(claimTask(id), "\"problems\": []");
        review(id, FIONA, "APPROVE").andExpect(status().isNoContent());
        complete(claimTask(id, IVAN), IVAN, "schedule-inspection", "\"visitAt\": \"%s\""
                .formatted(Instant.now().plus(Duration.ofHours(1)))).andExpect(status().isNoContent());
        jobs.fireTimer(id, "Event_VisitTime");
        complete(findTasks(id, "MINE", IVAN).getFirst(), IVAN, "record-inspection", """
                "outcome": "PASS", "report": "Everything is in order.", "structuralConcern": false, "safetyHazard": false
                """).andExpect(status().isNoContent());
        application(id).andExpect(jsonPath("$.application.status").value("AWAITING_DECISION"));
        return id;
    }
}
