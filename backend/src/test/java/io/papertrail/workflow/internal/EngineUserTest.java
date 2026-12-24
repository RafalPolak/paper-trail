package io.papertrail.workflow.internal;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.IdentityService;
import org.operaton.bpm.engine.OptimisticLockingException;
import org.operaton.bpm.engine.impl.identity.Authentication;
import org.springframework.dao.OptimisticLockingFailureException;

class EngineUserTest {

    private final IdentityService identity = mock();
    private final EngineUser engineUser = new EngineUser(identity);

    @Test
    void theEngineKnowsTheUserOnlyDuringTheCommand() {
        var previous = new Authentication("alice", null);
        when(identity.getCurrentAuthentication()).thenReturn(previous);
        Runnable command = mock();

        engineUser.run("carol", command);

        var order = inOrder(identity, command);
        order.verify(identity).setAuthenticatedUserId("carol");
        order.verify(command).run();
        order.verify(identity).setAuthentication(previous);
    }

    @Test
    void engineConflictsLookLikeAnyOtherConflict() {
        assertThatThrownBy(() -> engineUser.run("carol", () -> {
                    throw new OptimisticLockingException("task was updated");
                }))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }
}
