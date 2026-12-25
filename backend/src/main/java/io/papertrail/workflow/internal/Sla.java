package io.papertrail.workflow.internal;

import io.papertrail.workflow.Deadlines;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.Optional;
import org.operaton.bpm.engine.impl.util.ClockUtil;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Deadlines for BPMN models, such as {@code ${sla.dueDate('enquiryAnswer')}}. They come from
 * {@code papertrail.sla.*}, so a demo can use minutes where real life needs weeks (ADR-009).
 */
@Component("sla")
@EnableConfigurationProperties(SlaProperties.class)
public class Sla implements Deadlines {

    private final Map<String, Duration> durations;

    Sla(SlaProperties properties) {
        this.durations = properties.sla();
    }

    /** For timers. Returns ISO 8601, which is what BPMN expects. */
    public String duration(String name) {
        return find(name).toString();
    }

    /** For due dates of user tasks. */
    public Date dueDate(String name) {
        return Date.from(endOf(name));
    }

    @Override
    public Instant endOf(String name) {
        return ClockUtil.getCurrentTime().toInstant().plus(find(name));
    }

    private Duration find(String name) {
        return Optional.ofNullable(durations.get(name))
                .orElseThrow(() -> new IllegalArgumentException("Missing setting papertrail.sla." + name));
    }
}
