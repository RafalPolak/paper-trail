package io.papertrail.documents.adapter.out.persistence;

import io.papertrail.documents.domain.Document;
import io.papertrail.documents.domain.Documents;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/** Table {@code document}. The files are somewhere else, see {@code DocumentStorage}. */
interface JpaDocuments extends Documents, Repository<Document, UUID> {}
