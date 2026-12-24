package io.papertrail.timeline;

import java.time.Instant;
import java.util.List;

/** Takes part in the caller's transaction, so an entry exists only if the change itself does. */
public interface Timeline {

    /** Actor of entries that no person caused. */
    String SYSTEM = "system";

    record Entry(String type, String actor, Instant occurredAt) {}

    /** @param type what happened, such as {@code ENQUIRY_SUBMITTED} */
    void record(String caseId, String type, String actor);

    /** Oldest first. */
    List<Entry> of(String caseId);
}
