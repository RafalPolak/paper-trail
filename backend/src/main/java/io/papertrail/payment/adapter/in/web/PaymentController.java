package io.papertrail.payment.adapter.in.web;

import io.papertrail.api.generated.PaymentsApi;
import io.papertrail.identity.SignedInUser;
import io.papertrail.payment.application.PaymentDesk;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

/** Lets applicants pay their fee. */
@RestController
@PreAuthorize("hasRole('APPLICANT')")
class PaymentController implements PaymentsApi {

    private final PaymentDesk desk;
    private final SignedInUser signedInUser;

    PaymentController(PaymentDesk desk, SignedInUser signedInUser) {
        this.desk = desk;
        this.signedInUser = signedInUser;
    }

    @Override
    public ResponseEntity<Void> payFee(UUID applicationId) {
        desk.pay(applicationId, signedInUser.get().username());
        return ResponseEntity.noContent().build();
    }
}
