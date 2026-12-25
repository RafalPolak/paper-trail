package io.papertrail.notification;

/**
 * Sends emails. Only call it from an asynchronous process step, because sending can't be rolled back.
 */
public interface Notifications {

    /** @param key identifies this message. A second email with the same key is not sent. */
    record Email(String key, String recipient, String subject, String text) {}

    void send(Email email);

    /** The shared mailbox of a candidate group, such as {@code clerks}. */
    String mailboxOf(String group);
}
