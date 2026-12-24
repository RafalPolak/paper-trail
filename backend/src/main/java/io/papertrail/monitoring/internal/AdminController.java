package io.papertrail.monitoring.internal;

import io.papertrail.api.generated.AdminApi;
import io.papertrail.api.generated.model.Incident;
import io.papertrail.identity.SignedInUser;
import io.papertrail.workflow.Incidents;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasRole('ADMIN')")
class AdminController implements AdminApi {

    private final Incidents incidents;
    private final SignedInUser signedInUser;

    AdminController(Incidents incidents, SignedInUser signedInUser) {
        this.incidents = incidents;
        this.signedInUser = signedInUser;
    }

    @Override
    public ResponseEntity<List<Incident>> listIncidents() {
        return ResponseEntity.ok(incidents.findOpen().stream()
                .map(open -> new Incident(
                                open.id(),
                                open.processName(),
                                open.step(),
                                open.message(),
                                open.occurredAt().atOffset(ZoneOffset.UTC))
                        .businessKey(open.businessKey().orElse(null)))
                .toList());
    }

    @Override
    public ResponseEntity<Void> retryIncident(String incidentId) {
        incidents.retry(incidentId, signedInUser.get().username());
        return ResponseEntity.noContent().build();
    }
}
