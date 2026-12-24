package io.papertrail.notification.internal;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("papertrail.email")
record EmailProperties(String sender) {}
