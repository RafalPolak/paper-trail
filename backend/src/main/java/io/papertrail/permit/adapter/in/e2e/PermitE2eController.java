package io.papertrail.permit.adapter.in.e2e;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Lets end-to-end tests see the end of a permit. Exists only in the {@code e2e} profile, like all of {@code /e2e}. */
@RestController
@Profile("e2e")
class PermitE2eController {

    private final JdbcClient jdbc;

    PermitE2eController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @PutMapping("/e2e/permits/{applicationId}/expiry")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setExpiry(@PathVariable UUID applicationId, @RequestParam LocalDate date) {
        jdbc.sql("update permit_application set permit_expires_on = :date where id = :id")
                .param("date", date)
                .param("id", applicationId)
                .update();
    }
}
