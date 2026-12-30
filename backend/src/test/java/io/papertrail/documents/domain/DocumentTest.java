package io.papertrail.documents.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** What happens to the file names that browsers send. */
class DocumentTest {

    @ParameterizedTest
    @CsvSource({
        "plan.pdf, plan.pdf",
        "C:\\Users\\alice\\plan.pdf, plan.pdf",
        "../../etc/passwd, passwd",
        "'  plan\u0007.pdf ', plan.pdf"
    })
    void onlyTheNameOfTheFileIsKept(String original, String expected) {
        assertThat(named(original).filename()).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "folder/"})
    void aFileWithoutANameGetsOne(String original) {
        assertThat(named(original).filename()).isEqualTo("document");
    }

    @Test
    void aVeryLongNameKeepsItsEnding() {
        assertThat(named("x".repeat(300) + ".pdf").filename()).hasSize(255).endsWith("x.pdf");
    }

    /** The next upload of the same round replaces everything, but it stays the same document. */
    @Test
    void newContentReplacesTheOld() {
        var document = named("old.pdf");

        document.setContent("new.pdf", 2_000, "new-key", TestCases.NOW.plusSeconds(60));

        assertThat(document.filename()).isEqualTo("new.pdf");
        assertThat(document.size()).isEqualTo(2_000);
        assertThat(document.storageKey()).isEqualTo("new-key");
        assertThat(document.uploadedAt()).isEqualTo(TestCases.NOW.plusSeconds(60));
    }

    private static Document named(String original) {
        var document = new Document(TestCases.ID, DocumentType.PHOTOS, 1);
        document.setContent(original, 1, "key", TestCases.NOW);
        return document;
    }
}
