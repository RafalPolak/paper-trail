package io.papertrail.identity;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/** Gives access to the user behind the current request. */
@Component
public class SignedInUser {

    public CurrentUser get() {
        return CurrentUser.from((Jwt) SecurityContextHolder.getContext().getAuthentication().getPrincipal());
    }
}
