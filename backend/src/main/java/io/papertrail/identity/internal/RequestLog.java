package io.papertrail.identity.internal;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Writes one line for every request: what was asked for, how it ended, and how long it took. It leaves out the
 * query, the headers and the body, because they can contain personal data or tokens.
 */
class RequestLog extends OncePerRequestFilter {

    private static final Logger LOG = LoggerFactory.getLogger(RequestLog.class);

    /** The UI and the health check read all the time. Only what changes something is worth a line by default. */
    private static final Set<String> READING = Set.of("GET", "HEAD", "OPTIONS");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var start = System.nanoTime();
        var finished = false;
        try {
            chain.doFilter(request, response);
            finished = true;
        } finally {
            var millis = Duration.ofNanos(System.nanoTime() - start).toMillis();
            try (var _ = UserInLogs.nameUser()) {
                if (finished) {
                    report(request, response, millis);
                } else {
                    // The server logs the exception itself, with its stack trace.
                    LOG.error("{} {} failed after {} ms", request.getMethod(), request.getRequestURI(), millis);
                }
            }
        }
    }

    private static void report(HttpServletRequest request, HttpServletResponse response, long millis) {
        var status = response.getStatus();
        if (status == HttpStatus.UNAUTHORIZED.value() || status == HttpStatus.FORBIDDEN.value()) {
            // Says why a token was not accepted, for example because it is too old. Never contains the token.
            var reason = response.getHeader(HttpHeaders.WWW_AUTHENTICATE);
            LOG.warn("{} {} was refused with {} {}", request.getMethod(), request.getRequestURI(), status, reason);
            return;
        }
        var level = READING.contains(request.getMethod()) ? Level.DEBUG : Level.INFO;
        LOG.atLevel(level).log("{} {} -> {} in {} ms", request.getMethod(), request.getRequestURI(), status, millis);
    }
}
