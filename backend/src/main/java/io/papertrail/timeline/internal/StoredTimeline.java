package io.papertrail.timeline.internal;

import io.papertrail.timeline.Timeline;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional
class StoredTimeline implements Timeline {

    private final CaseEvents events;
    private final Clock clock;

    StoredTimeline(CaseEvents events, Clock clock) {
        this.events = events;
        this.clock = clock;
    }

    @Override
    public void record(String caseId, String type, String actor) {
        events.save(new CaseEvent(caseId, type, actor, clock.instant(), false));
    }

    @Override
    public void recordInternally(String caseId, String type, String actor) {
        events.save(new CaseEvent(caseId, type, actor, clock.instant(), true));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Entry> of(String caseId) {
        return events.findByCaseIdOrderById(caseId).stream()
                .map(event -> new Entry(event.type(), event.actor(), event.occurredAt(), event.isInternal()))
                .toList();
    }
}
