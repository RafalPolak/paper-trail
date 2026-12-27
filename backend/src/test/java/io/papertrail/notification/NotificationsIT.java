package io.papertrail.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.papertrail.notification.Notifications.Email;
import io.papertrail.support.IntegrationTest;
import io.papertrail.support.TestMail;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/** Emails and the transaction they are sent in. */
@IntegrationTest
class NotificationsIT {

    @Autowired
    Notifications notifications;

    @Autowired
    TransactionTemplate transaction;

    @Autowired
    TestMail mail;

    /** So a process can record that the address doesn't work and go on. */
    @Test
    void anUnknownAddressDoesNotSpoilTheTransaction() {
        var recipient = UUID.randomUUID() + "@paper-trail.example";
        mail.rejectAddress(recipient);

        var isSpoiled = transaction.execute(status -> {
            assertThatThrownBy(() -> notifications.send(new Email("test:" + recipient, recipient, "Hello", "Text")))
                    .isInstanceOf(UndeliverableException.class);
            return status.isRollbackOnly();
        });

        assertThat(isSpoiled).as("marked for rollback").isFalse();
    }

    @Test
    void aRepeatedStepDoesNotSendTheSameEmailTwice() {
        var recipient = UUID.randomUUID() + "@paper-trail.example";
        var email = new Email("test:" + recipient, recipient, "Hello", "Text");

        transaction.executeWithoutResult(status -> notifications.send(email));
        transaction.executeWithoutResult(status -> notifications.send(email));

        assertThat(mail.sentTo(recipient)).hasSize(1);
    }
}
