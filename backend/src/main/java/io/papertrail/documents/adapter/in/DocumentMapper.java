package io.papertrail.documents.adapter.in;

import io.papertrail.api.generated.model.DocumentSlot;
import io.papertrail.api.generated.model.PermitDocumentType;
import io.papertrail.api.generated.model.StoredDocument;
import io.papertrail.documents.domain.Document;
import io.papertrail.documents.domain.DocumentType;
import io.papertrail.documents.domain.Folder;
import java.time.ZoneOffset;
import java.util.List;

/** Translates between the API contract and the domain. */
public final class DocumentMapper {

    private DocumentMapper() {}

    public static DocumentType toDomain(PermitDocumentType type) {
        return DocumentType.valueOf(type.name());
    }

    public static List<DocumentSlot> toApi(Folder folder) {
        return folder.slots().stream()
                .map(slot -> new DocumentSlot(
                                PermitDocumentType.valueOf(slot.type().name()), slot.uploadable(), slot.needed())
                        .document(slot.document().map(DocumentMapper::toApi).orElse(null)))
                .toList();
    }

    private static StoredDocument toApi(Document document) {
        return new StoredDocument(
                document.filename(), document.size(), document.uploadedAt().atOffset(ZoneOffset.UTC));
    }
}
