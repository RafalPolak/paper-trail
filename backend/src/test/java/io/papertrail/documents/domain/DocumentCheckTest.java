package io.papertrail.documents.domain;

import static io.papertrail.documents.domain.DocumentType.OWNERSHIP_PROOF;
import static io.papertrail.documents.domain.DocumentType.PHOTOS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.papertrail.documents.domain.DocumentCheck.Outcome;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The rounds of a document check, and when we give up. */
class DocumentCheckTest {

    private static final int TWO_RESUBMISSIONS = 2;

    private final DocumentCheck check = new DocumentCheck(TestCases.ID);

    @Test
    void withoutProblemsTheDocumentsAreComplete() {
        check.screen(Set.of());

        assertThat(decide(Set.of(), null)).isEqualTo(Outcome.COMPLETE);
        assertThat(check.checkedBy()).contains("carol");
        assertThat(check.checkedAt()).contains(TestCases.NOW);
        assertThat(check.round()).isEqualTo(1);
    }

    @Test
    void aProblemStartsANewRound() {
        check.screen(Set.of(PHOTOS));

        assertThat(decide(Set.of(PHOTOS, OWNERSHIP_PROOF), "  The deed is not readable. ")).isEqualTo(Outcome.ASK_AGAIN);

        assertThat(check.round()).isEqualTo(2);
        assertThat(check.problems()).containsExactlyInAnyOrder(PHOTOS, OWNERSHIP_PROOF);
        assertThat(check.note()).contains("The deed is not readable.");
    }

    @Test
    void afterTheLastTryWeGiveUp() {
        assertThat(decide(Set.of(PHOTOS), "The photos are missing.")).isEqualTo(Outcome.ASK_AGAIN);
        assertThat(check.isTryLeft(TWO_RESUBMISSIONS)).isTrue();
        assertThat(decide(Set.of(PHOTOS), "The photos are blurred.")).isEqualTo(Outcome.ASK_AGAIN);
        assertThat(check.isTryLeft(TWO_RESUBMISSIONS)).isFalse();

        assertThat(decide(Set.of(PHOTOS), "The photos show another house.")).isEqualTo(Outcome.GIVE_UP);

        assertThat(check.round()).as("no further round").isEqualTo(3);
        assertThat(check.note()).contains("The photos show another house.");
    }

    @Test
    void missingDocumentsCannotBeOverlooked() {
        check.screen(Set.of(PHOTOS));

        assertThatThrownBy(() -> decide(Set.of(), null)).hasMessageContaining("never sent");
        assertThatThrownBy(() -> decide(Set.of(OWNERSHIP_PROOF), "The deed is not readable."))
                .hasMessageContaining("never sent");
        assertThat(check.checkedBy()).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void theApplicantHasToKnowWhatIsWrong(String note) {
        assertThatThrownBy(() -> decide(Set.of(PHOTOS), note)).hasMessageContaining("Tell the applicant");
        assertThat(check.round()).isEqualTo(1);
    }

    @Test
    void screeningForgetsSolvedProblemsButNotTheNote() {
        decide(Set.of(PHOTOS), "The photos are missing.");

        check.screen(Set.of());

        assertThat(check.problems()).isEmpty();
        assertThat(check.note()).contains("The photos are missing.");
    }

    private Outcome decide(Set<DocumentType> problems, String note) {
        return check.decide(problems, note, TWO_RESUBMISSIONS, "carol", TestCases.NOW);
    }
}
