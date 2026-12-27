package io.papertrail.documents.adapter.out.persistence;

import io.papertrail.documents.domain.DocumentCheck;
import io.papertrail.documents.domain.DocumentChecks;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/** Table {@code document_check}. */
interface JpaDocumentChecks extends DocumentChecks, Repository<DocumentCheck, UUID> {}
