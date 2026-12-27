package io.papertrail.appeal.adapter.in.web;

import io.papertrail.api.generated.AppealsApi;
import io.papertrail.api.generated.model.Appeal;
import io.papertrail.api.generated.model.NewAppeal;
import io.papertrail.appeal.adapter.in.AppealMapper;
import io.papertrail.appeal.application.AppealDesk;
import io.papertrail.identity.SignedInUser;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

/** Lets applicants appeal, and shows an appeal to them and to case staff. Both see different parts of it. */
@RestController
class AppealController implements AppealsApi {

    private final AppealDesk desk;
    private final SignedInUser signedInUser;

    AppealController(AppealDesk desk, SignedInUser signedInUser) {
        this.desk = desk;
        this.signedInUser = signedInUser;
    }

    @Override
    @PreAuthorize("hasRole('APPLICANT') or @signedInUser.get().isCaseStaff()")
    public ResponseEntity<List<Appeal>> listAppeals(UUID applicationId) {
        var user = signedInUser.get();
        return ResponseEntity.ok(desk.findVisible(applicationId, user).stream()
                .map(appeal -> AppealMapper.toApi(appeal, user.isCaseStaff()))
                .toList());
    }

    @Override
    @PreAuthorize("hasRole('APPLICANT')")
    public ResponseEntity<Void> fileAppeal(UUID applicationId, NewAppeal appeal) {
        desk.file(applicationId, appeal.getGrounds(), signedInUser.get().username());
        return ResponseEntity.noContent().build();
    }

    @Override
    @PreAuthorize("hasRole('APPLICANT')")
    public ResponseEntity<Void> withdrawAppeal(UUID applicationId) {
        desk.withdraw(applicationId, signedInUser.get().username());
        return ResponseEntity.noContent().build();
    }
}
