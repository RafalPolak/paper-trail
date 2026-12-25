package io.papertrail.documents.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.time.Instant;
import java.util.UUID;

/** An uploaded file. Every round of the check keeps its own, so we can always see what a clerk decided on. */
@Entity
public class Document {

    private static final int LONGEST_NAME = 255;

    @Id
    private UUID id;

    private UUID applicationId;

    @Enumerated(EnumType.STRING)
    private DocumentType type;

    private int round;
    private String filename;
    private long size;
    private String storageKey;
    private Instant uploadedAt;

    protected Document() {}

    public Document(UUID applicationId, DocumentType type, int round) {
        this.id = UUID.randomUUID();
        this.applicationId = applicationId;
        this.type = type;
        this.round = round;
    }

    public void setContent(String originalName, long size, String storageKey, Instant now) {
        this.filename = cleanUp(originalName);
        this.size = size;
        this.storageKey = storageKey;
        this.uploadedAt = now;
    }

    /** Browsers may send a whole path, and people may try worse. Files are never stored under this name. */
    private static String cleanUp(String name) {
        var clean = name == null
                ? ""
                : name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1)
                        .replaceAll("\\p{Cntrl}", "")
                        .strip();
        if (clean.isEmpty()) {
            return "document";
        }
        return clean.substring(Math.max(0, clean.length() - LONGEST_NAME));
    }

    public DocumentType type() {
        return type;
    }

    public int round() {
        return round;
    }

    public String filename() {
        return filename;
    }

    public long size() {
        return size;
    }

    /** Null until the first content is set. */
    public String storageKey() {
        return storageKey;
    }

    public Instant uploadedAt() {
        return uploadedAt;
    }
}
