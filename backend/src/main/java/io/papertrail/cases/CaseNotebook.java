package io.papertrail.cases;

import java.util.UUID;

/** Lets other modules leave a note in a case file. Staff can read it, the applicant can't. */
public interface CaseNotebook {

    void write(UUID applicationId, NoteKind kind, String text, String author);
}
