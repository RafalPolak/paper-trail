package io.papertrail.checks;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** A row that a check writes next to the engine, to see whether both commit together. */
@Entity
class CheckRecord {

    @Id
    private String id;

    private String note;

    protected CheckRecord() {}

    CheckRecord(String id, String note) {
        this.id = id;
        this.note = note;
    }
}
