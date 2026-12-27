package io.papertrail.shared.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.resilience.retry.MethodRetryEvent;
import org.springframework.stereotype.Component;

/**
 * Writes down when {@link io.papertrail.shared.RetryOnConflict} was needed. Users don't notice, but many of these
 * lines mean that people and background steps get in each other's way.
 */
@Component
class RetryLog {

    private static final Logger LOG = LoggerFactory.getLogger(RetryLog.class);

    private final LostRace lostRace = new LostRace();

    /** Spring reports every failure of such a method, also those that are simply the answer to the user. */
    @EventListener
    void on(MethodRetryEvent event) {
        if (!event.isRetryAborted() && lostRace.shouldRetry(event.getMethod(), event.getFailure())) {
            LOG.info(
                    "{}.{} lost a race against another change: {}",
                    event.getMethod().getDeclaringClass().getSimpleName(),
                    event.getMethod().getName(),
                    event.getFailure().getClass().getSimpleName());
        }
    }
}
