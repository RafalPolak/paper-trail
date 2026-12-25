package io.papertrail.documents.domain;

import java.util.List;
import java.util.UUID;

/** Where we remember which files there are. The files themselves are in the {@link DocumentStorage}. */
public interface Documents {

    Document save(Document document);

    List<Document> findByApplicationId(UUID applicationId);
}
