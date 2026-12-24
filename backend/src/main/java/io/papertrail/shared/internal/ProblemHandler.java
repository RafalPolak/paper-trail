package io.papertrail.shared.internal;

import io.papertrail.shared.ProblemException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns our exceptions into RFC 9457 responses. Spring already does this for invalid input. */
@RestControllerAdvice
class ProblemHandler {

    @ExceptionHandler
    ProblemDetail handle(ProblemException problem) {
        var status =
                switch (problem.kind()) {
                    case INVALID -> HttpStatus.BAD_REQUEST;
                    case NOT_FOUND -> HttpStatus.NOT_FOUND;
                    case FORBIDDEN -> HttpStatus.FORBIDDEN;
                    case CONFLICT -> HttpStatus.CONFLICT;
                };
        return problemDetail(status, problem.code(), problem.getMessage());
    }

    @ExceptionHandler
    ProblemDetail handle(OptimisticLockingFailureException concurrentChange) {
        return problemDetail(
                HttpStatus.CONFLICT,
                "CHANGED_MEANWHILE",
                "Someone else changed this at the same moment. Reload it and try again.");
    }

    private static ProblemDetail problemDetail(HttpStatus status, String code, String message) {
        var detail = ProblemDetail.forStatusAndDetail(status, message);
        detail.setProperty("code", code);
        return detail;
    }
}
