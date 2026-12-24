package io.papertrail.workflow.internal;

import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param sla how long each named deadline is, see {@link Sla} */
@ConfigurationProperties("papertrail")
record SlaProperties(Map<String, Duration> sla) {}
