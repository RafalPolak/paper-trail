package io.papertrail.identity;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.security.oauth2.jwt.Jwt;

/** How an access token becomes a user, also if parts of it are missing. */
class CurrentUserTest {

    @Test
    void readsRolesAndGroupsFromTheToken() {
        var user = CurrentUser.from(token()
                .claim("name", "Sam Supervisor")
                .claim("email", "sam@paper-trail.example")
                .claim("realm_access", Map.of("roles", List.of("SUPERVISOR", "uma_authorization")))
                .claim("groups", List.of("supervisors"))
                .build());

        assertThat(user).isEqualTo(new CurrentUser(
                "42", "sam", "Sam Supervisor", "sam@paper-trail.example", Set.of(Role.SUPERVISOR), Set.of("supervisors")));
    }

    @Test
    void fallsBackToTheUsernameAndToNoRights() {
        var user = CurrentUser.from(token().build());

        assertThat(user.displayName()).isEqualTo("sam");
        assertThat(user.roles()).isEmpty();
        assertThat(user.groups()).isEmpty();
    }

    @Test
    void ignoresMalformedRoles() {
        var user = CurrentUser.from(token().claim("realm_access", Map.of("roles", "ADMIN")).build());

        assertThat(user.roles()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void onlySomeRolesReadWholeCaseFiles(Role role) {
        var user = new CurrentUser("42", "sam", "Sam", "sam@paper-trail.example", Set.of(role), Set.of());

        assertThat(user.isCaseStaff())
                .isEqualTo(!Set.of(Role.APPLICANT, Role.INSPECTOR, Role.ENGINEER, Role.ADMIN).contains(role));
    }

    private static Jwt.Builder token() {
        return Jwt.withTokenValue("token").header("alg", "none").subject("42").claim("preferred_username", "sam");
    }
}
