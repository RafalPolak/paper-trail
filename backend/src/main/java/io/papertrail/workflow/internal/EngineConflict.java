package io.papertrail.workflow.internal;

import java.lang.reflect.Method;
import org.operaton.bpm.engine.OptimisticLockingException;
import org.springframework.resilience.retry.MethodRetryPredicate;

/**
 * Tells failures of the engine that a second try solves, because another step was faster, from those that would
 * only repeat.
 */
public class EngineConflict implements MethodRetryPredicate {

    /** "Cannot resolve parent of execution, perhaps it was deleted in the meantime". It has no exception class of its own. */
    private static final String PARENT_DELETED_MEANWHILE = "ENGINE-03077";

    @Override
    public boolean shouldRetry(Method method, Throwable failure) {
        return isConflict(failure);
    }

    /** The engine notices most conflicts while it writes, but some already while it reads. */
    static boolean isConflict(Throwable failure) {
        return failure instanceof OptimisticLockingException
                || String.valueOf(failure.getMessage()).startsWith(PARENT_DELETED_MEANWHILE);
    }
}
