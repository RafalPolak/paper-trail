package io.papertrail.documents.domain;

import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.PermitCase;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** All documents of an application, seen together with what we need and what may still change. */
public record Folder(PermitCase permitCase, List<Document> documents, Optional<DocumentCheck> check) {

    /**
     * One required document.
     *
     * @param uploadable whether the applicant can add or replace it right now
     * @param needed whether it still has to be sent, for the first time or again
     */
    public record Slot(DocumentType type, boolean uploadable, boolean needed, Optional<Document> document) {}

    public int round() {
        return check.map(DocumentCheck::round).orElse(1);
    }

    public Set<DocumentType> required() {
        return DocumentType.requiredFor(permitCase.project());
    }

    public List<Slot> slots() {
        return required().stream()
                .map(type -> new Slot(type, isUploadable(type), isNeeded(type), current(type)))
                .toList();
    }

    /** The newest version. */
    public Optional<Document> current(DocumentType type) {
        return documents.stream()
                .filter(document -> document.type() == type)
                .max(Comparator.comparingInt(Document::round));
    }

    public Set<DocumentType> missing() {
        return required().stream().filter(type -> current(type).isEmpty()).collect(Collectors.toSet());
    }

    public boolean isUploadable(DocumentType type) {
        return switch (permitCase.status()) {
            case DRAFT -> true;
            case AWAITING_DOCUMENTS -> isRequested(type);
            case SUBMITTED, IN_DOCUMENT_CHECK, IN_REVIEW, REJECTED_INCOMPLETE -> false;
        };
    }

    private boolean isNeeded(DocumentType type) {
        if (permitCase.status() == ApplicationStatus.AWAITING_DOCUMENTS) {
            return isRequested(type) && current(type).filter(document -> document.round() == round()).isEmpty();
        }
        return current(type).isEmpty();
    }

    private boolean isRequested(DocumentType type) {
        return check.filter(found -> found.problems().contains(type)).isPresent();
    }
}
