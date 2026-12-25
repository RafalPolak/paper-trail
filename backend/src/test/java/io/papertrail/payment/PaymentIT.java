package io.papertrail.payment;

import static io.papertrail.support.TestUsers.applicant;
import static io.papertrail.support.TestUsers.clerk;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.papertrail.support.IntegrationTest;
import io.papertrail.support.PermitJourney;
import org.junit.jupiter.api.Test;

/** The fee and its return after a withdrawal, through the public API and a real database. */
@IntegrationTest
class PaymentIT extends PermitJourney {

    @Test
    void theFeeIsPaidOnce() throws Exception {
        var id = submitted();
        jobs.runFor(id);
        assertThat(mail.sentTo(email)).singleElement()
                .satisfies(message -> assertThat(message.getText()).contains("The fee is 148 euros"));
        application(id)
                .andExpect(jsonPath("$.application.status").value("AWAITING_PAYMENT"))
                .andExpect(jsonPath("$.fee").value(148));
        mvc.perform(post("/api/applications/{id}/payment", id).with(applicant("bob"))).andExpect(status().isNotFound());

        pay(id).andExpect(status().isNoContent());

        application(id).andExpect(jsonPath("$.application.status").value("IN_DOCUMENT_CHECK"));
        pay(id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOTHING_TO_PAY"));
    }

    @Test
    void aFastApplicantIsNotAskedForTheFeeAgain() throws Exception {
        var id = submitted();
        pay(id);

        jobs.runFor(id);

        assertThat(mail.sentTo(email)).isEmpty();
    }

    @Test
    void withoutTheFeeTheApplicationIsClosed() throws Exception {
        var id = submitted();
        jobs.runFor(id);
        mail.forget(email);

        jobs.fireTimer(id, "Event_PaymentOverdue");
        jobs.runFor(id);

        assertThat(jobs.isFinished(id)).isTrue();
        assertThat(mail.sentTo(email)).singleElement()
                .satisfies(message -> assertThat(message.getSubject()).startsWith("We closed"));
        application(id).andExpect(jsonPath("$.application.status").value("CANCELLED_UNPAID"));
    }

    @Test
    void aWithdrawnApplicationStopsAndTheFeeIsReturned() throws Exception {
        var id = submitWithoutDocuments();
        application(id).andExpect(jsonPath("$.withdrawable").value(true));
        mvc.perform(post("/api/applications/{id}/withdrawal", id).with(applicant("bob")))
                .andExpect(status().isNotFound());

        withdraw(id).andExpect(status().isNoContent());

        assertThat(findTasks(id, "GROUPS", clerk("carol"))).isEmpty();
        application(id)
                .andExpect(jsonPath("$.application.status").value("WITHDRAWN"))
                .andExpect(jsonPath("$.timeline[*].type").value(not(hasItems("FEE_REFUNDED"))));
        jobs.runFor(id); // Returns the fee
        jobs.runFor(id); // Confirms the withdrawal
        assertThat(jobs.isFinished(id)).isTrue();
        assertThat(mail.sentTo(email)).singleElement()
                .satisfies(message -> assertThat(message.getSubject()).startsWith("You withdrew"));
        application(id)
                .andExpect(jsonPath("$.timeline[*].type").value(contains(
                        "APPLICATION_SUBMITTED",
                        "AWAITING_PAYMENT",
                        "FEE_PAID",
                        "IN_DOCUMENT_CHECK",
                        "WITHDRAWN",
                        "FEE_REFUNDED")));
        withdraw(id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_WITHDRAWABLE"));
    }

    @Test
    void whoWithdrawsBeforePayingGetsNothingBack() throws Exception {
        var id = submitted();
        jobs.runFor(id);

        withdraw(id).andExpect(status().isNoContent());
        jobs.runFor(id);
        jobs.runFor(id);

        assertThat(jobs.isFinished(id)).isTrue();
        application(id).andExpect(jsonPath("$.timeline[*].type")
                .value(contains("APPLICATION_SUBMITTED", "AWAITING_PAYMENT", "WITHDRAWN")));
    }

    @Test
    void itIsTooLateToWithdrawWhenTheDecisionIsNear() throws Exception {
        withdraw(readyToDecide())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NOT_WITHDRAWABLE"));
    }

    private String submitted() throws Exception {
        verifyIdentity();
        var id = draft();
        submit(id).andExpect(status().isNoContent());
        return id;
    }
}
