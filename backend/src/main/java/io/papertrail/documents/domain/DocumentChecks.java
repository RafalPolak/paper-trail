package io.papertrail.documents.domain;

import java.util.Optional;
import java.util.UUID;

/** Where checks are kept. */
public interface DocumentChecks {

    DocumentCheck save(DocumentCheck check);

    Optional<DocumentCheck> findById(UUID applicationId);
}
