package io.papertrail.shared;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.papertrail.support.IntegrationTest;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.RequestDispatcher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** What people see after an unexpected error: that it happened, but no details. */
@IntegrationTest
class ErrorPageIT {

    @Autowired
    MockMvc mvc;

    /** The server forwards to this address when something unexpected happens. */
    @Test
    void anUnexpectedErrorIsReportedAsSuchWithoutDetails() throws Exception {
        mvc.perform(get("/error").with(request -> {
                    request.setDispatcherType(DispatcherType.ERROR);
                    request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, 500);
                    request.setAttribute(RequestDispatcher.ERROR_EXCEPTION, new IllegalStateException("secret"));
                    return request;
                }))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").doesNotExist());
    }

    @Test
    void nobodyCanAskForItDirectly() throws Exception {
        mvc.perform(get("/error")).andExpect(status().isUnauthorized());
    }
}
