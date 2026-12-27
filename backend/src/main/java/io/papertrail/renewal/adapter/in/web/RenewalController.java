package io.papertrail.renewal.adapter.in.web;

import io.papertrail.api.generated.RenewalsApi;
import io.papertrail.identity.SignedInUser;
import io.papertrail.renewal.application.RenewalDesk;
import io.papertrail.renewal.domain.RenewalScan;
import io.papertrail.timeline.Timeline;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

/** Lets administrators start a search for expiring permits, and shows what came out of the latest ones. */
@RestController
@PreAuthorize("hasRole('ADMIN')")
class RenewalController implements RenewalsApi {

    private final RenewalDesk desk;
    private final SignedInUser signedInUser;

    RenewalController(RenewalDesk desk, SignedInUser signedInUser) {
        this.desk = desk;
        this.signedInUser = signedInUser;
    }

    @Override
    public ResponseEntity<Void> startRenewalScan() {
        desk.requestScan(signedInUser.get().username());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<List<io.papertrail.api.generated.model.RenewalScan>> listRenewalScans() {
        return ResponseEntity.ok(desk.latestScans().stream().map(RenewalController::toApi).toList());
    }

    private static io.papertrail.api.generated.model.RenewalScan toApi(RenewalScan scan) {
        var view = new io.papertrail.api.generated.model.RenewalScan(
                        scan.id(), scan.startedAt().atOffset(ZoneOffset.UTC), scan.found())
                .startedBy(scan.startedBy().equals(Timeline.SYSTEM) ? null : scan.startedBy());
        scan.result().ifPresent(result -> view.emailed(result.emailed())
                .reached(result.reached())
                .notReached(result.notReached())
                .finishedAt(result.finishedAt().atOffset(ZoneOffset.UTC)));
        return view;
    }
}
