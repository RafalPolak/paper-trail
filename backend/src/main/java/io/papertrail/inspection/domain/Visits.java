package io.papertrail.inspection.domain;

import java.util.List;
import java.util.UUID;

/** Where visits are kept. */
public interface Visits {

    Visit save(Visit visit);

    /** Oldest first. */
    List<Visit> findByApplicationIdOrderByNumber(UUID applicationId);
}
