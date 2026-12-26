package io.papertrail.renewal.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Where reminders are kept. */
public interface Reminders {

    Reminder save(Reminder reminder);

    Optional<Reminder> findById(UUID applicationId);

    List<Reminder> findByApplicationIdIn(Collection<UUID> applicationIds);

    List<Reminder> findByScanId(UUID scanId);
}
