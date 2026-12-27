package io.papertrail.appeal.application;

import io.papertrail.appeal.domain.Appeal;
import io.papertrail.appeal.domain.Appeals;
import io.papertrail.notification.Notifications;
import io.papertrail.notification.Notifications.Email;
import io.papertrail.permit.Decision;
import io.papertrail.permit.PermitCase;
import io.papertrail.permit.PermitCases;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What applicants read about their appeal. The process calls this in the background. */
@Service
@Transactional
public class AppealLetters {

    private static final Logger LOG = LoggerFactory.getLogger(AppealLetters.class);

    private final PermitCases permitCases;
    private final Appeals appeals;
    private final Notifications notifications;

    AppealLetters(PermitCases permitCases, Appeals appeals, Notifications notifications) {
        this.permitCases = permitCases;
        this.appeals = appeals;
        this.notifications = notifications;
    }

    public void sendRemand(UUID applicationId) {
        var permitCase = permitCases.getSubmitted(applicationId);
        send(permitCase, "appeal-remanded", "We decide again about %s", """
                your appeal was successful: a case officer decides again about your project at %s.

                This is why:

                %s

                You don't need to do anything. We write to you as soon as there is a new decision.
                """.formatted(address(permitCase), reasons(appeals.findById(applicationId).orElseThrow())));
    }

    /** Does nothing if nobody appealed. The applicant knows the reason and the deadline already. */
    public void sendFinalRejection(UUID applicationId) {
        var appeal = appeals.findById(applicationId);
        if (appeal.isEmpty()) {
            LOG.info("Case {}: no letter about the final rejection, because nobody appealed", applicationId);
            return;
        }
        var permitCase = permitCases.getSubmitted(applicationId);
        send(permitCase, "rejected-final", "The rejection of %s is final", explain(permitCase, appeal.get()));
    }

    private static String explain(PermitCase permitCase, Appeal appeal) {
        return switch (appeal.outcome().orElseThrow()) {
            case INADMISSIBLE -> """
                    we can't accept your appeal about your project at %s. This is why:

                    %s

                    The rejection is final.
                    """.formatted(address(permitCase), reasons(appeal));
            case DISMISSED -> """
                    we looked at your appeal about your project at %s, and the rejection stands. This is why:

                    %s

                    This decision is final.
                    """.formatted(address(permitCase), reasons(appeal));
            case WITHDRAWN -> """
                    you withdrew your appeal about your project at %s, so the rejection is final.
                    """.formatted(address(permitCase));
            // The appeal led to a second decision, and that was a rejection again.
            case REMANDED, UPHELD -> """
                    we decided again about your project at %s, and we still can't approve it. This is why:

                    %s

                    This decision is final.
                    """.formatted(
                    address(permitCase), permitCase.decision().map(Decision::reason).orElseThrow());
        };
    }

    private static String address(PermitCase permitCase) {
        return permitCase.project().siteAddress();
    }

    private static String reasons(Appeal appeal) {
        return String.join("\n\n", appeal.reasons());
    }

    private void send(PermitCase permitCase, String key, String subject, String text) {
        notifications.send(new Email(
                key + ":" + permitCase.id(),
                permitCase.applicant().email(),
                subject.formatted(permitCase.reference()),
                "Hello %s,\n\n%s\nPaper Trail permit office\n".formatted(permitCase.applicant().name(), text)));
    }
}
