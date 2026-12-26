package io.papertrail.renewal.application;

import java.time.Period;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param remindBefore how long before the end of a permit its holder hears from us */
@ConfigurationProperties("papertrail.renewals")
record RenewalProperties(Period remindBefore) {}
