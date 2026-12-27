package io.papertrail.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;

/** Technical problems reach users as something they can act on. */
class ProblemHandlerTest {

    @Test
    void concurrentChangesAreAConflictTheUserCanUnderstand() {
        var detail = new ProblemHandler().handle(new OptimisticLockingFailureException("row was updated"));

        assertThat(detail.getStatus()).isEqualTo(409);
        assertThat(detail.getDetail()).contains("Reload").doesNotContain("row");
        assertThat(detail.getProperties()).containsEntry("code", "CHANGED_MEANWHILE");
    }
}
