package io.papertrail.identity.internal;

import io.papertrail.api.generated.IdentityApi;
import io.papertrail.api.generated.model.Me;
import io.papertrail.api.generated.model.Role;
import io.papertrail.identity.CurrentUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.RestController;

@RestController
class IdentityController implements IdentityApi {

    @Override
    public ResponseEntity<Me> getMe() {
        var token = (Jwt) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        var user = CurrentUser.from(token);
        return ResponseEntity.ok(new Me(
                user.id(),
                user.username(),
                user.displayName(),
                user.roles().stream().sorted().map(role -> Role.valueOf(role.name())).toList(),
                user.groups().stream().sorted().toList()));
    }
}
