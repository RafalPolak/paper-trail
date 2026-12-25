package io.papertrail.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import io.papertrail.identity.Role;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Signs demo users in, without Keycloak. */
public final class TestUsers {

    private TestUsers() {}

    public static RequestPostProcessor applicant(String username) {
        return user(username, Role.APPLICANT);
    }

    public static RequestPostProcessor clerk(String username) {
        return user(username, Role.CLERK, "clerks");
    }

    public static RequestPostProcessor admin() {
        return user("adam", Role.ADMIN);
    }

    public static RequestPostProcessor user(String username, Role role, String... groups) {
        return jwt().jwt(token -> token.subject("id-of-" + username)
                        .claim("preferred_username", username)
                        .claim("name", username.substring(0, 1).toUpperCase() + username.substring(1))
                        .claim("email", username + "@paper-trail.example")
                        .claim("realm_access", Map.of("roles", List.of(role.name())))
                        .claim("groups", List.of(groups)))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
