package io.papertrail.notification;

import static org.assertj.core.api.Assertions.assertThat;

import io.papertrail.notification.Notifications.Email;
import io.papertrail.support.IntegrationTest;
import io.papertrail.support.TestMail;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
class NotificationsIT {

    @Autowired
    Notifications notifications;

    @Autowired
    TransactionTemplate transaction;

    @Autowired
    TestMail mail;

    @Test
    void aRepeatedStepDoesNotSendTheSameEmailTwice() {
        var recipient = UUID.randomUUID() + "@paper-trail.example";
        var email = new Email("test:" + recipient, recipient, "Hello", "Text");

        transaction.executeWithoutResult(status -> notifications.send(email));
        transaction.executeWithoutResult(status -> notifications.send(email));

        assertThat(mail.sentTo(recipient)).hasSize(1);
    }
}
