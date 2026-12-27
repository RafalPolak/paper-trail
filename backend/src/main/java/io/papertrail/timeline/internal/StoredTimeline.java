package io.papertrail.timeline.internal;

import io.papertrail.timeline.Timeline;
import java.time.Clock;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Keeps the timeline in the database, and repeats every entry in the log. Everything that happens to a case comes
 * through here, so searching the log for the ID of a case tells its whole story.
 */
@Component
@Transactional
class StoredTimeline implements Timeline {

    private static final Logger LOG = LoggerFactory.getLogger(StoredTimeline.class);

    private final CaseEvents events;
    private final Clock clock;

    StoredTimeline(CaseEvents events, Clock clock) {
        this.events = events;
        this.clock = clock;
    }

    @Override
    public void record(String caseId, String type, String actor) {
        save(caseId, type, actor, false);
    }

    @Override
    public void recordInternally(String caseId, String type, String actor) {
        save(caseId, type, actor, true);
    }

    private void save(String caseId, String type, String actor, boolean internal) {
        events.save(new CaseEvent(caseId, type, actor, clock.instant(), internal));
        // Only after the commit. A line about something that was rolled back would be a lie.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                LOG.info("Case {}: {} by {}", caseId, type, actor);
            }
        });
    }

    @Override
    @Transactional(readOnly = true)
    public List<Entry> of(String caseId) {
        return events.findByCaseIdOrderById(caseId).stream()
                .map(event -> new Entry(event.type(), event.actor(), event.occurredAt(), event.isInternal()))
                .toList();
    }
}
