package io.papertrail.documents.domain;

import static io.papertrail.documents.domain.DocumentType.OWNERSHIP_PROOF;
import static io.papertrail.documents.domain.DocumentType.PHOTOS;
import static io.papertrail.documents.domain.DocumentType.SITE_PLAN;
import static io.papertrail.documents.domain.TestCases.document;
import static io.papertrail.documents.domain.TestCases.renovation;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.papertrail.documents.domain.Folder.Slot;
import io.papertrail.permit.ApplicationStatus;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** What applicants can upload in which status, and what is still missing. */
class FolderTest {

    @Test
    void aDraftAcceptsEverythingAndNeedsWhatIsMissing() {
        var folder = new Folder(
                renovation(ApplicationStatus.DRAFT), List.of(document(PHOTOS, 1)), Optional.empty());

        assertThat(folder.round()).isEqualTo(1);
        assertThat(folder.missing()).containsExactly(OWNERSHIP_PROOF);
        assertThat(folder.slots())
                .extracting(Slot::type, Slot::uploadable, Slot::needed)
                .containsExactlyInAnyOrder(tuple(OWNERSHIP_PROOF, true, true), tuple(PHOTOS, true, false));
    }

    @Test
    void afterARequestOnlyTheRequestedDocumentsCanChange() {
        var folder = awaitingPhotos(document(PHOTOS, 1), document(OWNERSHIP_PROOF, 1));

        assertThat(folder.slots())
                .extracting(Slot::type, Slot::uploadable, Slot::needed)
                .containsExactlyInAnyOrder(tuple(OWNERSHIP_PROOF, false, false), tuple(PHOTOS, true, true));
    }

    @Test
    void aRequestIsMetByAFileFromTheNewRound() {
        var folder = awaitingPhotos(document(PHOTOS, 2), document(PHOTOS, 1), document(OWNERSHIP_PROOF, 1));

        assertThat(folder.slots()).noneMatch(Slot::needed);
        assertThat(folder.current(PHOTOS)).get().extracting(Document::round).isEqualTo(2);
    }

    @ParameterizedTest
    @EnumSource(
            value = ApplicationStatus.class,
            mode = EnumSource.Mode.EXCLUDE,
            names = {"DRAFT", "AWAITING_DOCUMENTS"})
    void otherwiseNothingCanChange(ApplicationStatus status) {
        var folder = new Folder(renovation(status), List.of(), Optional.empty());

        assertThat(folder.slots()).hasSize(2).noneMatch(Slot::uploadable);
    }

    @Test
    void documentsThatAreNoLongerRequiredDoNotShowUp() {
        var folder = new Folder(
                renovation(ApplicationStatus.DRAFT), List.of(document(SITE_PLAN, 1)), Optional.empty());

        assertThat(folder.slots()).extracting(Slot::type).containsExactlyInAnyOrder(OWNERSHIP_PROOF, PHOTOS);
    }

    private static Folder awaitingPhotos(Document... documents) {
        var check = new DocumentCheck(TestCases.ID);
        check.decide(Set.of(PHOTOS), "The photos are blurred.", 2, "carol", TestCases.NOW);
        return new Folder(renovation(ApplicationStatus.AWAITING_DOCUMENTS), List.of(documents), Optional.of(check));
    }
}
