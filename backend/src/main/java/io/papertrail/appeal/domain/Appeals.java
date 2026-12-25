package io.papertrail.appeal.domain;

import java.util.Optional;
import java.util.UUID;

/** Where appeals are kept. */
public interface Appeals {

    Appeal save(Appeal appeal);

    Optional<Appeal> findById(UUID applicationId);

    long count();
}
