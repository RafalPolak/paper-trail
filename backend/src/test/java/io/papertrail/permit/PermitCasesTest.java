package io.papertrail.permit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import io.papertrail.identity.CurrentUser;
import io.papertrail.identity.Role;
import io.papertrail.permit.PermitCase.Applicant;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The one place that decides who may see an application. */
class PermitCasesTest {

    private static final UUID ID = UUID.randomUUID();

    private final PermitCases cases = mock(PermitCases.class, CALLS_REAL_METHODS);

    @Test
    void applicantsSeeTheirOwnFromTheFirstDraftOn() {
        applicationOf("alice", ApplicationStatus.DRAFT);

        assertThat(cases.getVisible(ID, user("alice", Role.APPLICANT)).id()).isEqualTo(ID);
        assertHidden(user("bob", Role.APPLICANT));
    }

    @Test
    void staffSeeEverythingButDrafts() {
        var carol = user("carol", Role.CLERK);
        applicationOf("alice", ApplicationStatus.DRAFT);
        assertHidden(carol);

        applicationOf("alice", ApplicationStatus.SUBMITTED);
        assertThat(cases.getVisible(ID, carol).id()).isEqualTo(ID);
        assertHidden(user("ivan", Role.INSPECTOR));
    }

    /** People who work here build houses, too. */
    @Test
    void staffSeeTheirOwnDrafts() {
        applicationOf("carol", ApplicationStatus.DRAFT);

        assertThat(cases.getVisible(ID, user("carol", Role.CLERK, Role.APPLICANT)).id()).isEqualTo(ID);
    }

    private void applicationOf(String username, ApplicationStatus status) {
        var application = new PermitCase(
                ID,
                "PT-2026-000001",
                status,
                null,
                new Applicant(username, username, username + "@paper-trail.example"),
                Instant.EPOCH,
                Optional.empty(),
                Optional.empty(),
                Optional.empty());
        doReturn(Optional.of(application)).when(cases).findCase(any());
    }

    /** Looks the same as an application that doesn't exist. */
    private void assertHidden(CurrentUser user) {
        assertThatThrownBy(() -> cases.getVisible(ID, user)).hasMessageContaining("couldn't find");
    }

    private static CurrentUser user(String username, Role... roles) {
        return new CurrentUser("42", username, username, null, Set.of(roles), Set.of());
    }
}
