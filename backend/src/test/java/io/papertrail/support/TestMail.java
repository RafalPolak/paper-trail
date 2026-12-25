package io.papertrail.support;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.mail.MailSendException;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;

/** Collects emails instead of sending them, and can pretend that the mail server is down. */
public class TestMail implements MailSender {

    private final List<SimpleMailMessage> sent = new CopyOnWriteArrayList<>();
    private volatile boolean down;

    @Override
    public void send(SimpleMailMessage... messages) {
        if (down) {
            throw new MailSendException("mail server down");
        }
        sent.addAll(List.of(messages));
    }

    public void setDown(boolean down) {
        this.down = down;
    }

    /** So a test only sees what comes next. */
    public void forget(String recipient) {
        sent.removeIf(message -> List.of(message.getTo()).contains(recipient));
    }

    public List<SimpleMailMessage> sentTo(String recipient) {
        return sent.stream().filter(message -> List.of(message.getTo()).contains(recipient)).toList();
    }
}
