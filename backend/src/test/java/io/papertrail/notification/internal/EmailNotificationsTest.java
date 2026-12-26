package io.papertrail.notification.internal;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import io.papertrail.notification.Notifications.Email;
import io.papertrail.notification.UndeliverableException;
import io.papertrail.support.TestMail;
import jakarta.mail.Address;
import jakarta.mail.MessagingException;
import jakarta.mail.SendFailedException;
import java.time.Clock;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.mail.MailSendException;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;

/** Tells an address that doesn't exist from everything that may work later. */
class EmailNotificationsTest {

    private static final Email EMAIL = new Email("key", "bob@gone.example", "Hello", "Text");

    private final MailSender mailSender = mock();
    private final SentNotifications sent = mock();
    private final EmailNotifications notifications = new EmailNotifications(
            mailSender, sent, new EmailProperties("permits@paper-trail.example", "%s@x"), Clock.systemUTC());

    @Test
    void anUnknownAddressIsUndeliverable() {
        failWith(TestMail.rejectionOf("bob@gone.example"));

        assertThatThrownBy(() -> notifications.send(EMAIL))
                .isInstanceOf(UndeliverableException.class)
                .hasMessageContaining("bob@gone.example");

        verify(sent, never()).save(any());
    }

    static Stream<Exception> temporaryProblems() {
        return Stream.of(
                new MessagingException("421 Try again later"),
                new SendFailedException("452 Mailbox full"),
                new SendFailedException("452 Mailbox full", null, new Address[0], new Address[1], new Address[0]));
    }

    @ParameterizedTest
    @MethodSource("temporaryProblems")
    void everythingElseMayWorkLater(Exception problem) {
        failWith(problem);

        assertThatThrownBy(() -> notifications.send(EMAIL)).isInstanceOf(MailSendException.class);
    }

    private void failWith(Exception problem) {
        doThrow(new MailSendException(Map.of(new SimpleMailMessage(), problem)))
                .when(mailSender)
                .send(any(SimpleMailMessage.class));
    }
}
