package io.papertrail.identity.internal;

import io.papertrail.api.generated.IdentityApi;
import io.papertrail.api.generated.model.Me;
import io.papertrail.api.generated.model.Role;
import io.papertrail.identity.SignedInUser;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/** Tells the UI who is signed in, so that it only offers what this person may do. */
@RestController
class IdentityController implements IdentityApi {

    private final SignedInUser signedInUser;

    IdentityController(SignedInUser signedInUser) {
        this.signedInUser = signedInUser;
    }

    @Override
    public ResponseEntity<Me> getMe() {
        var user = signedInUser.get();
        return ResponseEntity.ok(new Me(
                user.id(),
                user.username(),
                user.displayName(),
                user.roles().stream().sorted().map(role -> Role.valueOf(role.name())).toList(),
                user.groups().stream().sorted().toList()));
    }
}
