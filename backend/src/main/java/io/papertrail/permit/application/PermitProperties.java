package io.papertrail.permit.application;

import java.time.Period;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param validity how long a permit can be used */
@ConfigurationProperties("papertrail.permits")
record PermitProperties(Period validity) {}
