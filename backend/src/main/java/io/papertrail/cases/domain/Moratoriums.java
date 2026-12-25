package io.papertrail.cases.domain;

import java.util.Optional;
import java.util.UUID;

/** Where moratoriums are kept. */
public interface Moratoriums {

    Moratorium save(Moratorium moratorium);

    Optional<Moratorium> findById(UUID id);
}
