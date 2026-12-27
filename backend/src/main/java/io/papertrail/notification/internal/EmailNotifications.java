package io.papertrail.notification.internal;

import io.papertrail.notification.Notifications;
import io.papertrail.notification.UndeliverableException;
import jakarta.mail.SendFailedException;
import java.time.Clock;
import java.util.Arrays;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.mail.MailSendException;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sends emails through the configured mail server, each of them once. The log names an email by its key, which
 * contains the kind of the message and the ID of the case, but nothing personal.
 */
@Component
@EnableConfigurationProperties(EmailProperties.class)
class EmailNotifications implements Notifications {

    private static final Logger LOG = LoggerFactory.getLogger(EmailNotifications.class);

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
            LOG.info("Email {} was already sent, so it isn't sent again", email.key());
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
            if (isAddressRejected(failure)) {
                LOG.warn("Email {} can't be delivered, because the mail server doesn't know the address", email.key());
                throw new UndeliverableException(email.recipient(), failure);
            }
            throw failure;
        }
        sent.save(new SentNotification(email.key(), email.recipient(), email.subject(), clock.instant()));
        LOG.info("Sent email {}", email.key());
    }

    /** Everything else, such as a full mailbox or a server that is down, may work later. */
    private static boolean isAddressRejected(MailSendException failure) {
        return Arrays.stream(failure.getMessageExceptions())
                .anyMatch(problem -> problem instanceof SendFailedException rejection
                        && rejection.getInvalidAddresses() != null
                        && rejection.getInvalidAddresses().length > 0);
    }
}
