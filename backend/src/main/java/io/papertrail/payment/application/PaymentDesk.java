package io.papertrail.payment.application;

import static io.papertrail.workflow.ProcessMessage.FEE_PAID;

import io.papertrail.payment.domain.Payment;
import io.papertrail.payment.domain.PaymentGateway;
import io.papertrail.payment.domain.Payments;
import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.PermitCases;
import io.papertrail.shared.ProblemException;
import io.papertrail.shared.RetryOnConflict;
import io.papertrail.timeline.Timeline;
import io.papertrail.workflow.Processes;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Takes the fee, and returns it when an application is withdrawn. */
@Service
@Transactional
public class PaymentDesk {

    private static final Logger LOG = LoggerFactory.getLogger(PaymentDesk.class);

    private final PermitCases permitCases;
    private final Payments payments;
    private final PaymentGateway gateway;
    private final Processes processes;
    private final Timeline timeline;
    private final Clock clock;

    PaymentDesk(
            PermitCases permitCases,
            Payments payments,
            PaymentGateway gateway,
            Processes processes,
            Timeline timeline,
            Clock clock) {
        this.permitCases = permitCases;
        this.payments = payments;
        this.gateway = gateway;
        this.processes = processes;
        this.timeline = timeline;
        this.clock = clock;
    }

    // ---- Applicants

    /** Charges the applicant last, so that no money moves if anything else fails. */
    @RetryOnConflict
    public void pay(UUID applicationId, String username) {
        var permitCase = permitCases.getOwn(applicationId, username);
        if (permitCase.status() != ApplicationStatus.AWAITING_PAYMENT) {
            throw ProblemException.conflict("NOTHING_TO_PAY", "There is nothing to pay right now.");
        }
        var fee = permitCase.terms().orElseThrow().fee();
        var payment = payments.save(new Payment(applicationId, fee, clock.instant()));
        timeline.record(applicationId.toString(), "FEE_PAID", username);
        processes.deliver(FEE_PAID, applicationId.toString(), username);
        payment.confirm(gateway.charge(applicationId, payment.amount()));
    }

    @Transactional(readOnly = true)
    public boolean hasPayments() {
        return payments.count() > 0;
    }

    // ---- The process

    /** Separate from the payment, because this is the step that a withdrawal undoes. */
    public void book(UUID applicationId) {
        var payment = get(applicationId);
        payment.book(clock.instant());
        LOG.info("Case {}: booked a fee of {} euros", applicationId, payment.amount());
    }

    /** In the background. */
    public void refund(UUID applicationId) {
        var payment = get(applicationId);
        payment.refund(clock.instant());
        timeline.record(applicationId.toString(), "FEE_REFUNDED", Timeline.SYSTEM);
        gateway.refund(applicationId, payment.receipt());
    }

    private Payment get(UUID applicationId) {
        return payments.findByApplicationId(applicationId).orElseThrow();
    }
}
