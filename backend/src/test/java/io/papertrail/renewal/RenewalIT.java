package io.papertrail.renewal;

import static io.papertrail.support.TestUsers.admin;
import static io.papertrail.support.TestUsers.clerk;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.papertrail.support.IntegrationTest;
import io.papertrail.support.PermitJourney;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** P7, through the public API and a real database. */
@IntegrationTest
class RenewalIT extends PermitJourney {

    @Autowired
    JdbcClient jdbc;

    @Test
    void aHolderIsRemindedOnce() throws Exception {
        var id = permitExpiringIn(10);

        var scan = scan();
        latestScan()
                .andExpect(jsonPath("$[0].startedBy").value("adam"))
                .andExpect(jsonPath("$[0].found").value(1))
                .andExpect(jsonPath("$[0].finishedAt").doesNotExist());
        jobs.runUntilIdle(scan);

        assertThat(jobs.isFinished(scan)).isTrue();
        assertThat(mail.sentTo(email)).singleElement()
                .satisfies(message -> assertThat(message.getText()).contains("BP-").contains("is valid until"));
        latestScan()
                .andExpect(jsonPath("$[0].emailed").value(1))
                .andExpect(jsonPath("$[0].reached").value(0))
                .andExpect(jsonPath("$[0].notReached").value(0))
                .andExpect(jsonPath("$[0].finishedAt").isNotEmpty());
        application(id).andExpect(jsonPath("$.timeline[*].type").value(hasItems("RENEWAL_REMINDER_SENT")));

        assertThat(jobs.isFinished(scan())).as("a second scan has nothing to do").isTrue();
        latestScan()
                .andExpect(jsonPath("$[0].found").value(0))
                .andExpect(jsonPath("$[0].emailed").value(0))
                .andExpect(jsonPath("$[0].finishedAt").isNotEmpty());
        assertThat(mail.sentTo(email)).hasSize(1);
    }

    @Test
    void aClerkContactsHoldersWhoseAddressDoesNotWork() throws Exception {
        var id = permitExpiringIn(10);
        mail.rejectAddress(email);

        var scan = scan();
        jobs.runUntilIdle(scan);

        assertThat(jobs.isFinished(scan)).isFalse();
        mvc.perform(get("/api/admin/processes/pt-permit-renewal-reminders/instances").with(admin()))
                .andExpect(jsonPath("$.items[0].businessKey").value(scan))
                .andExpect(jsonPath("$.items[0].caseName").value(startsWith("Search of ")));
        var taskId = claimTask(id);
        openTask(taskId, clerk("carol"))
                .andExpect(jsonPath("$.task.title").value("12 Mill Lane, 10115 Riverton"))
                .andExpect(jsonPath("$.context.applicationId").value(id))
                .andExpect(jsonPath("$.context.failedEmail").value(email))
                .andExpect(jsonPath("$.context.postalAddress").value("12 Mill Lane, 10115 Riverton"))
                .andExpect(jsonPath("$.context.permitNumber").isNotEmpty())
                .andExpect(jsonPath("$.context.expiresOn").isNotEmpty());
        complete(taskId, clerk("carol"), "contact-holder", """
                "reached": true, "note": "Sent a letter and got a call."
                """).andExpect(status().isNoContent());

        assertThat(jobs.isFinished(scan)).isTrue();
        latestScan()
                .andExpect(jsonPath("$[0].emailed").value(0))
                .andExpect(jsonPath("$[0].reached").value(1));
        mvc.perform(get("/api/cases/{id}", id).with(OSCAR))
                .andExpect(jsonPath("$.notes[0].kind").value("RENEWAL_CONTACT"))
                .andExpect(jsonPath("$.notes[0].text").value("Sent a letter and got a call."))
                .andExpect(jsonPath("$.notes[0].author").value("carol"))
                .andExpect(jsonPath("$.timeline[?(@.type == 'HOLDER_REACHED')].actor").value(contains("carol")));
        application(id).andExpect(jsonPath("$.timeline[*].type").value(not(hasItems("HOLDER_REACHED"))));
    }

    @Test
    void someHoldersStayOutOfReach() throws Exception {
        var id = permitExpiringIn(10);
        mail.rejectAddress(email);
        jobs.runUntilIdle(scan());

        complete(claimTask(id), clerk("carol"), "contact-holder", """
                "reached": false, "note": "The letter came back."
                """).andExpect(status().isNoContent());

        latestScan().andExpect(jsonPath("$[0].notReached").value(1));
    }

    /** That is a technical problem. Phoning everybody would be a strange answer to it. */
    @Test
    void aBrokenMailServerDoesNotCreateWorkForClerks() throws Exception {
        var id = permitExpiringIn(10);
        var scan = scan();
        mail.setDown(true);
        jobs.failUntilIncident(scan);
        assertThat(findTasks(id, "GROUPS", clerk("carol"))).isEmpty();

        mail.setDown(false);
        jobs.runUntilIdle(scan);

        assertThat(jobs.isFinished(scan)).isTrue();
        assertThat(mail.sentTo(email)).hasSize(1);
    }

    @Test
    void onlyPermitsThatExpireSoonAreFound() throws Exception {
        var id = permitExpiringIn(61);
        assertThat(foundByScan()).as("in 61 days").isZero();
        expireIn(id, -1);
        assertThat(foundByScan()).as("yesterday").isZero();
        expireIn(id, 60);

        assertThat(foundByScan()).as("in 60 days").isOne();
    }

    @Test
    void twoScansAtTheSameTimeSendOneEmail() throws Exception {
        permitExpiringIn(10);
        var first = scan();
        var second = scan();

        jobs.runUntilIdle(first);
        jobs.runUntilIdle(second);

        assertThat(mail.sentTo(email)).hasSize(1);
        assertThat(jobs.isFinished(second)).isTrue();
        latestScan().andExpect(jsonPath("$[0].emailed").value(0)).andExpect(jsonPath("$[1].emailed").value(1));
    }

    @Test
    void theDailyTimerNeedsNoAdministrator() throws Exception {
        permitExpiringIn(10);

        jobs.fireStartTimer("Event_EveryMorning");

        latestScan().andExpect(jsonPath("$[0].startedBy").doesNotExist());
        jobs.runUntilIdle(latestScanId());
        assertThat(mail.sentTo(email)).hasSize(1);
        latestScan().andExpect(jsonPath("$[0].finishedAt").isNotEmpty());
    }

    @Test
    void scansAreOnlyForAdministrators() throws Exception {
        for (var outsider : List.of(clerk("carol"), SAM)) {
            mvc.perform(post("/api/admin/renewal-scans").with(outsider)).andExpect(status().isForbidden());
            scans(outsider).andExpect(status().isForbidden());
        }
    }

    private String permitExpiringIn(int days) throws Exception {
        var id = readyToDecide();
        complete(claimTask(id, OSCAR), OSCAR, "decide-application", "\"approved\": true")
                .andExpect(status().isNoContent());
        jobs.runFor(id);
        mail.forget(email);
        expireIn(id, days);
        return id;
    }

    /** Nobody wants to wait three years. */
    private void expireIn(String id, int days) {
        jdbc.sql("""
                        update permit_application
                        set permit_expires_on = (now() at time zone 'Europe/Berlin')::date + :days where id = :id""")
                .param("days", days)
                .param("id", UUID.fromString(id))
                .update();
    }

    /** @return the business key of the process */
    private String scan() throws Exception {
        mvc.perform(post("/api/admin/renewal-scans").with(admin())).andExpect(status().isNoContent());
        return latestScanId();
    }

    /** Finishes the scan, too. Otherwise the next test would find the same permit. */
    private int foundByScan() throws Exception {
        jobs.runUntilIdle(scan());
        return JsonPath.read(latestScan().andReturn().getResponse().getContentAsString(), "$[0].found");
    }

    private String latestScanId() throws Exception {
        return JsonPath.read(latestScan().andReturn().getResponse().getContentAsString(), "$[0].id");
    }

    private ResultActions latestScan() throws Exception {
        return scans(admin()).andExpect(status().isOk());
    }

    private ResultActions scans(RequestPostProcessor user) throws Exception {
        return mvc.perform(get("/api/admin/renewal-scans").with(user));
    }
}
