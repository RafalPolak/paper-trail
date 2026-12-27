package io.papertrail.inspection.adapter.in.web;

import io.papertrail.api.generated.InspectionsApi;
import io.papertrail.api.generated.model.SiteVisit;
import io.papertrail.identity.SignedInUser;
import io.papertrail.inspection.adapter.in.VisitMapper;
import io.papertrail.inspection.application.InspectionDesk;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

/** What applicants and case staff see of the visits. Inspectors work through the inbox. */
@RestController
class InspectionController implements InspectionsApi {

    private final InspectionDesk desk;
    private final SignedInUser signedInUser;

    InspectionController(InspectionDesk desk, SignedInUser signedInUser) {
        this.desk = desk;
        this.signedInUser = signedInUser;
    }

    @Override
    @PreAuthorize("hasRole('APPLICANT') or @signedInUser.get().isCaseStaff()")
    public ResponseEntity<List<SiteVisit>> listVisits(UUID applicationId) {
        return ResponseEntity.ok(VisitMapper.toApi(desk.findVisible(applicationId, signedInUser.get())));
    }

    @Override
    @PreAuthorize("hasRole('APPLICANT')")
    public ResponseEntity<Void> completeRemediation(UUID applicationId) {
        desk.completeRemediation(applicationId, signedInUser.get().username());
        return ResponseEntity.noContent().build();
    }
}
