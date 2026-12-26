package io.papertrail.support;

import jakarta.mail.Address;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.mail.MailSendException;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;

/** Collects emails instead of sending them, and can pretend that the mail server is down. */
public class TestMail implements MailSender {

    private final List<SimpleMailMessage> sent = new CopyOnWriteArrayList<>();
    private final Set<String> unknownAddresses = ConcurrentHashMap.newKeySet();
    private volatile boolean down;

    @Override
    public void send(SimpleMailMessage... messages) {
        if (down) {
            throw new MailSendException("mail server down");
        }
        for (var message : messages) {
            for (var recipient : message.getTo()) {
                if (unknownAddresses.contains(recipient)) {
                    throw new MailSendException(Map.of(message, rejectionOf(recipient)));
                }
            }
        }
        sent.addAll(List.of(messages));
    }

    public void setDown(boolean down) {
        this.down = down;
    }

    /** From now on, the server says that nobody has this address. */
    public void rejectAddress(String recipient) {
        unknownAddresses.add(recipient);
    }

    /** What a real mail server's answer looks like to the application. */
    public static SendFailedException rejectionOf(String recipient) {
        try {
            var invalid = new Address[] {new InternetAddress(recipient)};
            return new SendFailedException("550 No such user", null, new Address[0], new Address[0], invalid);
        } catch (AddressException e) {
            throw new IllegalArgumentException(e);
        }
    }

    /** So a test only sees what comes next. */
    public void forget(String recipient) {
        sent.removeIf(message -> List.of(message.getTo()).contains(recipient));
    }

    public List<SimpleMailMessage> sentTo(String recipient) {
        return sent.stream().filter(message -> List.of(message.getTo()).contains(recipient)).toList();
    }
}
