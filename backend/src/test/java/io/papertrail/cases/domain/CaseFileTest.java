package io.papertrail.cases.domain;

import static org.assertj.core.api.Assertions.assertThat;

import io.papertrail.cases.NoteKind;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** What people write about cases is kept as they meant it, together with who wrote it and when. */
class CaseFileTest {

    private static final Instant NOW = Instant.parse("2026-06-15T12:00:00Z");

    @Test
    void aNoteRemembersItsAuthor() {
        var note = new CaseNote(UUID.randomUUID(), NoteKind.OVERDUE_CASE, " The plans are huge. \n", "sam", NOW);

        assertThat(note.kind()).isEqualTo(NoteKind.OVERDUE_CASE);
        assertThat(note.text()).isEqualTo("The plans are huge.");
        assertThat(note.author()).isEqualTo("sam");
        assertThat(note.writtenAt()).isEqualTo(NOW);
    }

    @Test
    void aMoratoriumRemembersWhoDeclaredIt() {
        var moratorium = new Moratorium(" The dam is damaged. ", "adam", NOW);

        assertThat(moratorium.id()).isNotNull();
        assertThat(moratorium.reason()).isEqualTo("The dam is damaged.");
        assertThat(moratorium.declaredBy()).isEqualTo("adam");
        assertThat(moratorium.declaredAt()).isEqualTo(NOW);
    }
}
