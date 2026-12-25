package io.papertrail.permit;

import io.papertrail.shared.ProblemException;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.Instant;

/**
 * What the office decided about an application.
 *
 * @param reason what the applicant reads. Always there if the application is rejected.
 * @param signedBy the supervisor who confirmed or refused an approval, if one was needed
 */
@Embeddable
public record Decision(
        boolean approved,
        @Column(name = "decision_reason") String reason,
        String decidedBy,
        Instant decidedAt,
        String signedBy) {

    public Decision {
        if (!approved && (reason == null || reason.isBlank())) {
            throw ProblemException.invalid("REASON_MISSING", "Tell the applicant why the application is rejected.");
        }
        reason = reason == null || reason.isBlank() ? null : reason.strip();
    }

    /** A supervisor confirms the approval, or refuses it and gives a reason. */
    public Decision sign(boolean confirmed, String refusal, String supervisor) {
        if (supervisor.equals(decidedBy)) {
            throw ProblemException.forbidden(
                    "SIGNER_DECIDED", "You approved this application yourself. Someone else has to sign.");
        }
        return new Decision(confirmed, confirmed ? reason : refusal, decidedBy, decidedAt, supervisor);
    }
}
