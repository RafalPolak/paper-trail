package io.papertrail.notification.internal;

import org.springframework.data.repository.Repository;

interface SentNotifications extends Repository<SentNotification, String> {

    SentNotification save(SentNotification notification);

    boolean existsById(String dedupeKey);
}
