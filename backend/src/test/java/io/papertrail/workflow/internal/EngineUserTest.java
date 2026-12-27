package io.papertrail.workflow.internal;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.operaton.bpm.engine.IdentityService;
import org.operaton.bpm.engine.OptimisticLockingException;
import org.operaton.bpm.engine.ProcessEngineException;
import org.operaton.bpm.engine.impl.identity.Authentication;
import org.springframework.dao.OptimisticLockingFailureException;

/** The engine knows who acts, and its conflicts look like all others. */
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

    static Stream<ProcessEngineException> conflicts() {
        return Stream.of(
                new OptimisticLockingException("task was updated"),
                new ProcessEngineException("ENGINE-03077 Cannot resolve parent with id '1' of execution '2'"));
    }

    @ParameterizedTest
    @MethodSource("conflicts")
    void engineConflictsLookLikeAnyOtherConflict(ProcessEngineException conflict) {
        assertThatThrownBy(() -> engineUser.run("carol", () -> {
                    throw conflict;
                }))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }

    @Test
    void otherProblemsOfTheEngineStayWhatTheyAre() {
        var problem = new ProcessEngineException("ENGINE-16004 Unknown property used in expression");

        assertThatThrownBy(() -> engineUser.run("carol", () -> {
                    throw problem;
                }))
                .isSameAs(problem);
    }
}
