package io.papertrail.applicant.adapter.in.web;

import io.papertrail.api.generated.ApplicantApi;
import io.papertrail.api.generated.model.ApplicantDetails;
import io.papertrail.api.generated.model.ApplicantProfile;
import io.papertrail.api.generated.model.TimelineEntry;
import io.papertrail.api.generated.model.VerificationStatus;
import io.papertrail.applicant.adapter.in.ApplicantMapper;
import io.papertrail.applicant.application.ApplicantDesk;
import io.papertrail.applicant.domain.Account;
import io.papertrail.applicant.domain.Profile;
import io.papertrail.identity.SignedInUser;
import io.papertrail.timeline.Timeline;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

/** The applicant's own profile. There is no way to ask for somebody else's. */
@RestController
@PreAuthorize("hasRole('APPLICANT')")
class ApplicantController implements ApplicantApi {

    private final ApplicantDesk desk;
    private final Timeline timeline;
    private final SignedInUser signedInUser;

    ApplicantController(ApplicantDesk desk, Timeline timeline, SignedInUser signedInUser) {
        this.desk = desk;
        this.timeline = timeline;
        this.signedInUser = signedInUser;
    }

    @Override
    public ResponseEntity<ApplicantProfile> getMyProfile() {
        return ResponseEntity.ok(desk.findOwn(signedInUser.get().username())
                .map(this::toApi)
                .orElseGet(() -> new ApplicantProfile(VerificationStatus.NOT_SUBMITTED, List.of())));
    }

    @Override
    public ResponseEntity<ApplicantProfile> submitMyProfile(ApplicantDetails details) {
        var user = signedInUser.get();
        var account = new Account(user.username(), user.displayName(), user.email());
        return ResponseEntity.ok(toApi(desk.submit(account, ApplicantMapper.toDomain(details))));
    }

    private ApplicantProfile toApi(Profile profile) {
        // Applicants see what happened, but not which clerk did it.
        var history = timeline.of(profile.id().toString()).stream()
                .map(entry -> new TimelineEntry(entry.type(), entry.occurredAt().atOffset(ZoneOffset.UTC)))
                .toList();
        return new ApplicantProfile(VerificationStatus.valueOf(profile.status().name()), history)
                .details(ApplicantMapper.toApi(profile.details()))
                .rejectionReason(profile.rejectionReason().orElse(null));
    }
}
