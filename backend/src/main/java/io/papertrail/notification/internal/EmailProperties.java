package io.papertrail.notification.internal;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param groupMailbox address pattern for candidate groups, with {@code %s} for the group */
@ConfigurationProperties("papertrail.email")
record EmailProperties(String sender, String groupMailbox) {}
