package io.papertrail.timeline.internal;

import java.util.List;
import org.springframework.data.repository.Repository;

/** Table {@code case_event}. Entries are only ever added. */
interface CaseEvents extends Repository<CaseEvent, Long> {

    CaseEvent save(CaseEvent event);

    List<CaseEvent> findByCaseIdOrderById(String caseId);
}
