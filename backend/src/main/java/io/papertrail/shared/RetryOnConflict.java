package io.papertrail.shared;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.resilience.annotation.Retryable;

/**
 * For everything people do to a running process. A background step, such as sending an email, may finish
 * at the same moment and change the same process. Then the whole transaction runs again with fresh data,
 * so nobody notices. If a colleague was faster instead, the second try finds out and says so.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 3, delay = 50, jitter = 25)
public @interface RetryOnConflict {}
