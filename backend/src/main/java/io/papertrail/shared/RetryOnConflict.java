package io.papertrail.shared;

import io.papertrail.shared.internal.LostRace;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.resilience.annotation.Retryable;

/**
 * For everything people do to a running process, and for everything that may only exist once. A background
 * step, such as sending an email, may finish at the same moment and change the same process. Or someone
 * clicks twice, and both requests want to create the same thing. Then the whole transaction runs again with
 * fresh data, so nobody notices. If a colleague was faster instead, the second try finds out and says so.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Retryable(predicate = LostRace.class, maxRetries = 3, delay = 50, jitter = 25)
public @interface RetryOnConflict {}
