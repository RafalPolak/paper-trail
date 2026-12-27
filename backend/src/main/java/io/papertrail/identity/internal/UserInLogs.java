package io.papertrail.identity.internal;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.MDC;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Puts the name of the signed-in user on every log line of their request. Runs right after the token is checked. */
class UserInLogs extends OncePerRequestFilter {

    /** Also the name of the field in JSON logs. */
    static final String FIELD = "user";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try (var _ = nameUser()) {
            chain.doFilter(request, response);
        }
    }

    /**
     * Use it in a try block. The thread works for somebody else afterwards, so the name must not stay behind.
     *
     * @return null if nobody is signed in, which a try block accepts
     */
    static MDC.MDCCloseable nameUser() {
        var user = SecurityContextHolder.getContext().getAuthentication();
        return user == null ? null : MDC.putCloseable(FIELD, user.getName());
    }
}
