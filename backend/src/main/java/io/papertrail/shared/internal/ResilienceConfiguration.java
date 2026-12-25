package io.papertrail.shared.internal;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/** Switches on {@link io.papertrail.shared.RetryOnConflict}. Retries start outside of the transaction. */
@Configuration(proxyBeanMethods = false)
@EnableResilientMethods
class ResilienceConfiguration {}
