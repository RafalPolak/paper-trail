package io.papertrail.cases.domain;

import java.util.List;
import java.util.UUID;

/** Where notes are kept. */
public interface CaseNotes {

    CaseNote save(CaseNote note);

    /** Oldest first. */
    List<CaseNote> findByApplicationIdOrderByWrittenAt(UUID applicationId);
}
