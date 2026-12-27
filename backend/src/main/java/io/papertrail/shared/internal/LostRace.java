package io.papertrail.shared.internal;

import java.lang.reflect.Method;
import java.sql.SQLException;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.resilience.retry.MethodRetryPredicate;

/** Tells failures that a second try solves, because someone else was faster, from those that would only repeat. */
public class LostRace implements MethodRetryPredicate {

    /** "unique_violation" in the SQL standard. Other constraints fail every time, so they are not on the list. */
    private static final String DUPLICATE = "23505";

    @Override
    public boolean shouldRetry(Method method, Throwable failure) {
        return failure instanceof OptimisticLockingFailureException || isDuplicate(failure);
    }

    /** Two transactions created the same row. The second try finds the row of the first one. */
    private static boolean isDuplicate(Throwable failure) {
        return failure instanceof DataIntegrityViolationException
                && NestedExceptionUtils.getMostSpecificCause(failure) instanceof SQLException problem
                && DUPLICATE.equals(problem.getSQLState());
    }
}
