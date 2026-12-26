package io.papertrail.notification.internal;

import io.papertrail.notification.Notifications;
import io.papertrail.notification.UndeliverableException;
import jakarta.mail.SendFailedException;
import java.time.Clock;
import java.util.Arrays;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.mail.MailSendException;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@EnableConfigurationProperties(EmailProperties.class)
class EmailNotifications implements Notifications {

    private final MailSender mailSender;
    private final SentNotifications sent;
    private final EmailProperties properties;
    private final Clock clock;

    EmailNotifications(MailSender mailSender, SentNotifications sent, EmailProperties properties, Clock clock) {
        this.mailSender = mailSender;
        this.sent = sent;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public String mailboxOf(String group) {
        return properties.groupMailbox().formatted(group);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, noRollbackFor = UndeliverableException.class)
    public void send(Email email) {
        if (sent.existsById(email.key())) {
            return;
        }
        var message = new SimpleMailMessage();
        message.setFrom(properties.sender());
        message.setTo(email.recipient());
        message.setSubject(email.subject());
        message.setText(email.text());
        try {
            mailSender.send(message);
        } catch (MailSendException failure) {
            throw isAddressRejected(failure) ? new UndeliverableException(email.recipient(), failure) : failure;
        }
        sent.save(new SentNotification(email.key(), email.recipient(), email.subject(), clock.instant()));
    }

    /** Everything else, such as a full mailbox or a server that is down, may work later. */
    private static boolean isAddressRejected(MailSendException failure) {
        return Arrays.stream(failure.getMessageExceptions())
                .anyMatch(problem -> problem instanceof SendFailedException rejection
                        && rejection.getInvalidAddresses() != null
                        && rejection.getInvalidAddresses().length > 0);
    }
}
