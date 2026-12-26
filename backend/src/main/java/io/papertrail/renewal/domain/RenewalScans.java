package io.papertrail.renewal.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Where scans are kept. */
public interface RenewalScans {

    RenewalScan save(RenewalScan scan);

    Optional<RenewalScan> findById(UUID id);

    List<RenewalScan> findByIdIn(Collection<UUID> ids);

    /** Newest first. */
    List<RenewalScan> findTop20ByOrderByStartedAtDesc();
}
