package io.papertrail.notification.internal;

import org.springframework.data.repository.Repository;

/** Table {@code notification}: which emails went out. */
interface SentNotifications extends Repository<SentNotification, String> {

    SentNotification save(SentNotification notification);

    boolean existsById(String dedupeKey);
}
