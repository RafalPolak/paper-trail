package io.papertrail.permit.adapter.in.e2e;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.papertrail.support.IntegrationTest;
import io.papertrail.support.PermitJourney;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The helper for end-to-end tests really changes the permit. */
@IntegrationTest
class PermitE2eControllerIT extends PermitJourney {

    @Autowired
    JdbcClient jdbc;

    @Test
    void movesTheEndOfAPermit() throws Exception {
        var id = readyToDecide();
        complete(claimTask(id, OSCAR), OSCAR, "decide-application", "\"approved\": true")
                .andExpect(status().isNoContent());

        new PermitE2eController(jdbc).setExpiry(UUID.fromString(id), LocalDate.of(2099, 12, 31));

        application(id).andExpect(jsonPath("$.permit.expiresOn").value("2099-12-31"));
    }
}
