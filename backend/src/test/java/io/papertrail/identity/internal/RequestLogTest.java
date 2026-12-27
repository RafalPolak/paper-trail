package io.papertrail.identity.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.MDC;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** What the log says about a request, and what it must never say. */
@ExtendWith(OutputCaptureExtension.class)
class RequestLogTest {

    private String userDuringTheRequest;

    @BeforeEach
    void signIn() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("alice", "secret-token"));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void aChangeIsWrittenDownWithoutTheQuery(CapturedOutput output) throws Exception {
        run("POST", answerWith(204));

        assertThat(output).contains("POST /api/enquiries -> 204 in ").doesNotContain("alice@", "secret-token");
    }

    /** The inbox alone asks every 15 seconds. */
    @Test
    void readingIsNotWorthALine(CapturedOutput output) throws Exception {
        run("GET", answerWith(200));

        assertThat(output).doesNotContain("/api/enquiries");
    }

    @Test
    void aRefusedRequestIsAWarningWithItsReason(CapturedOutput output) throws Exception {
        run("GET", (request, response) -> {
            ((HttpServletResponse) response).setHeader("WWW-Authenticate", "Bearer error_description=\"Jwt expired\"");
            ((HttpServletResponse) response).setStatus(401);
        });
        run("GET", answerWith(403));

        assertThat(output)
                .contains("WARN", "GET /api/enquiries was refused with 401 Bearer error_description=\"Jwt expired\"")
                .contains("GET /api/enquiries was refused with 403");
    }

    @Test
    void anUnexpectedErrorIsWrittenDownAndPassedOn(CapturedOutput output) {
        assertThatThrownBy(() -> run("POST", (request, response) -> {
                    throw new ServletException("disk full");
                }))
                .hasMessage("disk full");

        assertThat(output).contains("ERROR", "POST /api/enquiries failed after ");
    }

    @Test
    void everyLineOfARequestKnowsTheUserAndTheNextRequestDoesNot() throws Exception {
        run("POST", answerWith(204));

        assertThat(userDuringTheRequest).isEqualTo("alice");
        assertThat(MDC.get(UserInLogs.FIELD)).isNull();
    }

    @Test
    void nobodyHasToBeSignedIn() throws Exception {
        signOut();

        run("POST", answerWith(204));

        assertThat(userDuringTheRequest).isNull();
    }

    private FilterChain answerWith(int status) {
        return (request, response) -> {
            userDuringTheRequest = MDC.get(UserInLogs.FIELD);
            ((HttpServletResponse) response).setStatus(status);
        };
    }

    /** In the same order as in {@link SecurityConfiguration}. */
    private static void run(String method, FilterChain application) throws Exception {
        var request = new MockHttpServletRequest(method, "/api/enquiries");
        request.setQueryString("email=alice@paper-trail.example");
        new RequestLog().doFilter(
                request,
                new MockHttpServletResponse(),
                (inner, response) -> new UserInLogs().doFilter(inner, response, application));
    }
}
