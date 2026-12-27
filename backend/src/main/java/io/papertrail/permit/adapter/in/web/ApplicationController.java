package io.papertrail.permit.adapter.in.web;

import io.papertrail.api.generated.ApplicationsApi;
import io.papertrail.api.generated.model.Application;
import io.papertrail.api.generated.model.ApplicationData;
import io.papertrail.api.generated.model.ApplicationDetails;
import io.papertrail.api.generated.model.TimelineEntry;
import io.papertrail.identity.SignedInUser;
import io.papertrail.permit.Decision;
import io.papertrail.permit.PermitCaseMapper;
import io.papertrail.permit.ProjectDataMapper;
import io.papertrail.permit.Terms;
import io.papertrail.permit.application.PermitDesk;
import io.papertrail.permit.domain.Contact;
import io.papertrail.permit.domain.PermitApplication;
import io.papertrail.timeline.Timeline;
import java.net.URI;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

/** The applicant's own applications, from the first draft to the permit. */
@RestController
@PreAuthorize("hasRole('APPLICANT')")
class ApplicationController implements ApplicationsApi {

    private final PermitDesk desk;
    private final Timeline timeline;
    private final SignedInUser signedInUser;

    ApplicationController(PermitDesk desk, Timeline timeline, SignedInUser signedInUser) {
        this.desk = desk;
        this.timeline = timeline;
        this.signedInUser = signedInUser;
    }

    @Override
    public ResponseEntity<Application> createApplication(ApplicationData data) {
        var user = signedInUser.get();
        var applicant = new Contact(user.username(), user.displayName(), user.email());
        var application = desk.draft(applicant, ProjectDataMapper.toDomain(data));
        return ResponseEntity.created(URI.create("/api/applications/" + application.id())).body(toApi(application));
    }

    @Override
    public ResponseEntity<Application> updateApplication(UUID applicationId, ApplicationData data) {
        var username = signedInUser.get().username();
        return ResponseEntity.ok(toApi(desk.change(applicationId, ProjectDataMapper.toDomain(data), username)));
    }

    @Override
    public ResponseEntity<Void> submitApplication(UUID applicationId) {
        desk.submit(applicationId, signedInUser.get().username());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> withdrawApplication(UUID applicationId) {
        desk.withdraw(applicationId, signedInUser.get().username());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<List<Application>> listMyApplications() {
        return ResponseEntity.ok(desk.findOwn(signedInUser.get().username()).stream()
                .map(ApplicationController::toApi)
                .toList());
    }

    @Override
    public ResponseEntity<ApplicationDetails> getApplication(UUID applicationId) {
        var application = desk.getOwn(applicationId, signedInUser.get().username());
        // Applicants see what happened, but not which clerk did it, and nothing that isn't final yet.
        var history = timeline.of(applicationId.toString()).stream()
                .filter(entry -> !entry.internal())
                .map(entry -> new TimelineEntry(entry.type(), entry.occurredAt().atOffset(ZoneOffset.UTC)))
                .toList();
        return ResponseEntity.ok(new ApplicationDetails(
                        toApi(application),
                        ProjectDataMapper.toApi(application.project()),
                        application.isWithdrawable(),
                        history)
                .fee(application.terms().map(Terms::fee).orElse(null))
                .decisionReason(application.announcedDecision().map(Decision::reason).orElse(null))
                .appealUntil(application.appealUntil().map(until -> until.atOffset(ZoneOffset.UTC)).orElse(null))
                .permit(application.permit().map(PermitCaseMapper::toApi).orElse(null)));
    }

    private static Application toApi(PermitApplication application) {
        return PermitCaseMapper.toApi(application.toCase());
    }
}
