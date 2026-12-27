package io.papertrail.enquiry.adapter.in.web;

import io.papertrail.api.generated.EnquiriesApi;
import io.papertrail.api.generated.model.EnquiryDetails;
import io.papertrail.api.generated.model.EnquiryStatus;
import io.papertrail.api.generated.model.NewEnquiry;
import io.papertrail.api.generated.model.TimelineEntry;
import io.papertrail.enquiry.application.EnquiryDesk;
import io.papertrail.enquiry.domain.Applicant;
import io.papertrail.enquiry.domain.Enquiry;
import io.papertrail.identity.SignedInUser;
import io.papertrail.timeline.Timeline;
import java.net.URI;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

/** The applicant's own questions. Clerks answer them through the inbox. */
@RestController
@PreAuthorize("hasRole('APPLICANT')")
class EnquiryController implements EnquiriesApi {

    private final EnquiryDesk desk;
    private final Timeline timeline;
    private final SignedInUser signedInUser;

    EnquiryController(EnquiryDesk desk, Timeline timeline, SignedInUser signedInUser) {
        this.desk = desk;
        this.timeline = timeline;
        this.signedInUser = signedInUser;
    }

    @Override
    public ResponseEntity<io.papertrail.api.generated.model.Enquiry> submitEnquiry(NewEnquiry request) {
        var user = signedInUser.get();
        var applicant = new Applicant(user.username(), user.displayName(), user.email());
        var enquiry = desk.submit(applicant, request.getSubject(), request.getQuestion());
        return ResponseEntity.created(URI.create("/api/enquiries/" + enquiry.id())).body(toApi(enquiry));
    }

    @Override
    public ResponseEntity<List<io.papertrail.api.generated.model.Enquiry>> listMyEnquiries() {
        return ResponseEntity.ok(desk.findOwn(signedInUser.get().username()).stream()
                .map(EnquiryController::toApi)
                .toList());
    }

    @Override
    public ResponseEntity<EnquiryDetails> getEnquiry(UUID enquiryId) {
        var enquiry = desk.getOwn(enquiryId, signedInUser.get().username());
        // Applicants see what happened, but not which clerk did it.
        var history = timeline.of(enquiryId.toString()).stream()
                .map(entry -> new TimelineEntry(entry.type(), entry.occurredAt().atOffset(ZoneOffset.UTC)))
                .toList();
        return ResponseEntity.ok(new EnquiryDetails(toApi(enquiry), enquiry.question(), history)
                .answer(enquiry.answer().orElse(null)));
    }

    private static io.papertrail.api.generated.model.Enquiry toApi(Enquiry enquiry) {
        return new io.papertrail.api.generated.model.Enquiry(
                enquiry.id(),
                enquiry.reference(),
                enquiry.subject(),
                EnquiryStatus.valueOf(enquiry.status().name()),
                enquiry.submittedAt().atOffset(ZoneOffset.UTC));
    }
}
