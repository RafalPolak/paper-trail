package io.papertrail.monitoring.internal;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import io.papertrail.workflow.Incidents;
import io.papertrail.workflow.ProcessMonitor;
import org.springframework.stereotype.Component;

/** Numbers for a monitoring system. An alert on stuck steps is the most useful one. */
@Component
class ProcessMetrics implements MeterBinder {

    private final Incidents incidents;
    private final ProcessMonitor monitor;

    ProcessMetrics(Incidents incidents, ProcessMonitor monitor) {
        this.incidents = incidents;
        this.monitor = monitor;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        Gauge.builder("papertrail.steps.stuck", incidents, Incidents::countOpen)
                .description("Steps that failed too often and wait for an administrator")
                .register(registry);
        Gauge.builder("papertrail.processes.running", monitor, ProcessMetrics::countRunning)
                .description("Process instances that are not finished yet")
                .register(registry);
    }

    private static double countRunning(ProcessMonitor monitor) {
        return monitor.summarize().stream().mapToLong(ProcessMonitor.Summary::running).sum();
    }
}
