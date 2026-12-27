package io.papertrail.shared.internal;

import io.papertrail.shared.ProblemException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns our exceptions into RFC 9457 responses. Spring already does this for invalid input. */
@RestControllerAdvice
class ProblemHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ProblemHandler.class);

    @ExceptionHandler
    ProblemDetail handle(ProblemException problem) {
        var status =
                switch (problem.kind()) {
                    case INVALID -> HttpStatus.BAD_REQUEST;
                    case NOT_FOUND -> HttpStatus.NOT_FOUND;
                    case FORBIDDEN -> HttpStatus.FORBIDDEN;
                    case CONFLICT -> HttpStatus.CONFLICT;
                };
        LOG.info("Refused with {} {}", status.value(), problem.code());
        return problemDetail(status, problem.code(), problem.getMessage());
    }

    @ExceptionHandler
    ProblemDetail handle(OptimisticLockingFailureException concurrentChange) {
        LOG.warn("Gave up, because someone else keeps changing the same data: {}", concurrentChange.getMessage());
        return problemDetail(
                HttpStatus.CONFLICT,
                "CHANGED_MEANWHILE",
                "Someone else changed this at the same moment. Reload it and try again.");
    }

    /** A query or path parameter outside of the limits in the API contract. Spring only covers the request body. */
    @ExceptionHandler
    ProblemDetail handle(ConstraintViolationException invalid) {
        var problems = invalid.getConstraintViolations().stream()
                .map(violation -> nameOf(violation) + " " + violation.getMessage())
                .sorted()
                .collect(Collectors.joining(", "));
        LOG.info("Refused with 400, because {}", problems);
        return problemDetail(HttpStatus.BAD_REQUEST, "INVALID_PARAMETER", "Please check this: " + problems + ".");
    }

    /** The path starts with the Java method, such as {@code listCases.page}. Callers only know the parameter. */
    private static String nameOf(ConstraintViolation<?> violation) {
        var path = violation.getPropertyPath().toString();
        return path.substring(path.lastIndexOf('.') + 1);
    }

    private static ProblemDetail problemDetail(HttpStatus status, String code, String message) {
        var detail = ProblemDetail.forStatusAndDetail(status, message);
        detail.setProperty("code", code);
        return detail;
    }
}
