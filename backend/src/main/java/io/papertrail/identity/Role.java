package io.papertrail.identity;

import java.util.Arrays;
import java.util.Optional;

/** Roles decide which parts of the API a user may call. Groups decide which tasks they see. */
public enum Role {
    APPLICANT,
    CLERK,
    INSPECTOR,
    ENGINEER,
    DEPT_REVIEWER,
    CASE_OFFICER,
    SUPERVISOR,
    APPEALS_BOARD,
    APPEALS_CHAIR,
    ADMIN;

    /** Keycloak also issues technical roles such as {@code offline_access}. Those are not ours. */
    static Optional<Role> fromClaim(String name) {
        return Arrays.stream(values()).filter(role -> role.name().equals(name)).findFirst();
    }
}
