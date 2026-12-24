package io.papertrail.workflow.internal;

import java.util.function.Supplier;
import org.operaton.bpm.engine.IdentityService;
import org.operaton.bpm.engine.OptimisticLockingException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;

/** Runs engine commands in the name of a user, so the engine's history shows who did what. */
@Component
class EngineUser {

    private final IdentityService identity;

    EngineUser(IdentityService identity) {
        this.identity = identity;
    }

    <T> T call(String username, Supplier<T> command) {
        var previous = identity.getCurrentAuthentication();
        identity.setAuthenticatedUserId(username);
        try {
            return command.get();
        } catch (OptimisticLockingException concurrentChange) {
            // The rest of the application only knows Spring's exception.
            throw new OptimisticLockingFailureException("Changed by someone else", concurrentChange);
        } finally {
            identity.setAuthentication(previous);
        }
    }

    void run(String username, Runnable command) {
        call(username, () -> {
            command.run();
            return null;
        });
    }
}
