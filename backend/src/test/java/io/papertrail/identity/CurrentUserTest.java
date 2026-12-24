package io.papertrail.identity;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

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

    private static Jwt.Builder token() {
        return Jwt.withTokenValue("token").header("alg", "none").subject("42").claim("preferred_username", "sam");
    }
}
