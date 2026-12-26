package io.papertrail.notification;

/** The mail server answered that this address doesn't exist. Trying again is useless. */
public class UndeliverableException extends RuntimeException {

    public UndeliverableException(String recipient, Throwable cause) {
        super("The mail server doesn't accept " + recipient, cause);
    }
}
