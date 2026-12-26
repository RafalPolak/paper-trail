package io.papertrail.cases.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Where moratoriums are kept. */
public interface Moratoriums {

    Moratorium save(Moratorium moratorium);

    Optional<Moratorium> findById(UUID id);

    /** Newest first. */
    List<Moratorium> findTop20ByOrderByDeclaredAtDesc();
}
