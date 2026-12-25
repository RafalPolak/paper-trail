package io.papertrail.identity;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * The signed-in user, read from their access token.
 *
 * @param username identifies the user in our data and in the engine. Keycloak doesn't allow changing it.
 * @param groups candidate groups, used to route process tasks
 */
public record CurrentUser(
        String id, String username, String displayName, String email, Set<Role> roles, Set<String> groups) {

    private static final Set<Role> CASE_STAFF = Set.of(
            Role.CLERK,
            Role.DEPT_REVIEWER,
            Role.CASE_OFFICER,
            Role.SUPERVISOR,
            Role.APPEALS_BOARD,
            Role.APPEALS_CHAIR);

    public CurrentUser {
        roles = Set.copyOf(roles);
        groups = Set.copyOf(groups);
    }

    /** Whether this person needs whole case files for their work, not only the task in front of them. */
    public boolean isCaseStaff() {
        return !Collections.disjoint(roles, CASE_STAFF);
    }

    public static CurrentUser from(Jwt token) {
        var username = token.getClaimAsString("preferred_username");
        return new CurrentUser(
                token.getSubject(),
                username,
                Optional.ofNullable(token.getClaimAsString("name")).orElse(username),
                token.getClaimAsString("email"),
                rolesOf(token),
                new TreeSet<>(Optional.ofNullable(token.getClaimAsStringList("groups")).orElse(List.of())));
    }

    private static Set<Role> rolesOf(Jwt token) {
        Map<String, Object> realmAccess = token.getClaimAsMap("realm_access");
        if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> names)) {
            return Set.of();
        }
        return names.stream()
                .map(String::valueOf)
                .flatMap(name -> Role.fromClaim(name).stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
