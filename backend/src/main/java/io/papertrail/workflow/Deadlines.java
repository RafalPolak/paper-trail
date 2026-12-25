package io.papertrail.workflow;

import java.time.Instant;

/** The deadlines of the BPMN models, for texts that mention them (ADR-009). */
public interface Deadlines {

    /** @param name as in {@code papertrail.sla.*}, such as {@code appealWindow} */
    Instant endOf(String name);
}
