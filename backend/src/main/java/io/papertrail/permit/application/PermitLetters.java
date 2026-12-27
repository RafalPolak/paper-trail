package io.papertrail.permit.application;

import io.papertrail.notification.Notifications;
import io.papertrail.notification.Notifications.Email;
import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.domain.PermitApplication;
import io.papertrail.permit.domain.PermitApplications;
import io.papertrail.shared.OfficeTime;
import io.papertrail.timeline.Timeline;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What the office writes to applicants. The process calls all of this in the background. */
@Service
@Transactional
public class PermitLetters {

    private static final Logger LOG = LoggerFactory.getLogger(PermitLetters.class);

    private final PermitApplications applications;
    private final Notifications notifications;
    private final Timeline timeline;
    private final OfficeTime officeTime;

    PermitLetters(
            PermitApplications applications, Notifications notifications, Timeline timeline, OfficeTime officeTime) {
        this.applications = applications;
        this.notifications = notifications;
        this.timeline = timeline;
        this.officeTime = officeTime;
    }

    /** Does nothing if the applicant was faster than this email. */
    public void sendFeeRequest(UUID applicationId) {
        var application = get(applicationId);
        if (application.status() != ApplicationStatus.AWAITING_PAYMENT) {
            LOG.info("Case {}: no request for the fee, the applicant was faster", applicationId);
            return;
        }
        send(application, "fee-requested", "The fee for your application %s", """
                we received your application for %s. The fee is %d euros.

                Sign in and pay it, so that we can start working on your application.
                """.formatted(
                application.project().siteAddress(), application.terms().orElseThrow().fee()));
    }

    public void sendCancellation(UUID applicationId) {
        var application = get(applicationId);
        send(application, "cancelled-unpaid", "We closed your application %s", """
                we didn't receive the fee for your application for %s in time, so we closed it.

                You are welcome to apply again.
                """.formatted(application.project().siteAddress()));
    }

    public void sendWithdrawalConfirmation(UUID applicationId) {
        var application = get(applicationId);
        send(application, "withdrawn", "You withdrew your application %s", """
                we stopped working on your application for %s, as you asked us to.

                If you had paid the fee already, you get it back.
                """.formatted(application.project().siteAddress()));
    }

    public void sendIncompleteRejection(UUID applicationId) {
        var application = get(applicationId);
        send(application, "rejected-incomplete", "Your application %s was rejected", """
                we had to reject your application for %s, because we didn't receive all the documents we need.

                You are welcome to apply again once you have them.
                """.formatted(application.project().siteAddress()));
        timeline.record(applicationId.toString(), "REJECTION_SENT", Timeline.SYSTEM);
    }

    /**
     * Does nothing if an inspector was faster than this email. After repairs, the applicant waits for an
     * inspector once more, and hears about that delay as well.
     */
    public void sendDelayNotice(UUID applicationId) {
        var application = get(applicationId);
        if (application.status() != ApplicationStatus.AWAITING_INSPECTION) {
            LOG.info("Case {}: no notice about a delay, the inspection goes on", applicationId);
            return;
        }
        send(application, "inspection-delayed:" + countWaits(applicationId), "The inspection for %s takes longer", """
                we haven't found a date for the inspection at %s yet. We are sorry about the delay.

                You don't need to do anything. We write to you as soon as there is a date.
                """.formatted(application.project().siteAddress()));
    }

    /** How often the case has waited for an inspector so far, including right now. */
    private long countWaits(UUID applicationId) {
        return timeline.of(applicationId.toString()).stream()
                .filter(entry -> entry.type().equals(ApplicationStatus.AWAITING_INSPECTION.name()))
                .count();
    }

    public void sendApproval(UUID applicationId) {
        var application = get(applicationId);
        var permit = application.permit().orElseThrow();
        send(application, "approved", "Your permit for %s", """
                good news: your project at %s is approved.

                Your permit has the number %s and is valid until %s.
                """.formatted(
                application.project().siteAddress(), permit.number(), officeTime.format(permit.expiresOn())));
        timeline.record(applicationId.toString(), "PERMIT_SENT", Timeline.SYSTEM);
    }

    /** Does nothing if the applicant was faster than this email and has already appealed. */
    public void sendRejection(UUID applicationId) {
        var application = get(applicationId);
        if (application.status() != ApplicationStatus.REJECTED) {
            LOG.info("Case {}: no letter about the rejection, the applicant was faster", applicationId);
            return;
        }
        send(application, "rejected", "Your application %s was rejected", """
                we can't approve your project at %s. This is why:

                %s

                If you disagree, sign in and appeal. You can do that until %s.
                """.formatted(
                application.project().siteAddress(),
                application.decision().orElseThrow().reason(),
                officeTime.format(application.appealUntil().orElseThrow())));
        timeline.record(applicationId.toString(), "REJECTION_SENT", Timeline.SYSTEM);
    }

    private PermitApplication get(UUID applicationId) {
        return applications.findById(applicationId).orElseThrow();
    }

    /** @param key together with the application, it identifies the email, so it is never sent twice */
    private void send(PermitApplication application, String key, String subject, String text) {
        notifications.send(new Email(
                key + ":" + application.id(),
                application.applicant().email(),
                subject.formatted(application.reference()),
                "Hello %s,\n\n%s\nPaper Trail permit office\n".formatted(application.applicant().name(), text)));
    }
}
