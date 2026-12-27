package io.papertrail.documents.domain;

import static io.papertrail.documents.domain.DocumentType.FLOOR_PLAN;
import static io.papertrail.documents.domain.DocumentType.HERITAGE_STATEMENT;
import static io.papertrail.documents.domain.DocumentType.OWNERSHIP_PROOF;
import static io.papertrail.documents.domain.DocumentType.PHOTOS;
import static io.papertrail.documents.domain.DocumentType.SITE_PLAN;
import static org.assertj.core.api.Assertions.assertThat;

import io.papertrail.permit.PermitType;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Which project needs which documents. */
class DocumentTypeTest {

    static Stream<Arguments> requirements() {
        return Stream.of(
                Arguments.of(PermitType.NEW_BUILDING, Set.of(SITE_PLAN, FLOOR_PLAN, OWNERSHIP_PROOF)),
                Arguments.of(PermitType.EXTENSION, Set.of(SITE_PLAN, FLOOR_PLAN, OWNERSHIP_PROOF, PHOTOS)),
                Arguments.of(PermitType.RENOVATION, Set.of(OWNERSHIP_PROOF, PHOTOS)),
                Arguments.of(PermitType.DEMOLITION, Set.of(SITE_PLAN, OWNERSHIP_PROOF, PHOTOS)));
    }

    @ParameterizedTest
    @MethodSource("requirements")
    void everyKindOfProjectNeedsItsOwnDocuments(PermitType type, Set<DocumentType> expected) {
        assertThat(DocumentType.requiredFor(TestCases.project(type, false))).isEqualTo(expected);
    }

    @Test
    void theHeritageZoneAddsAStatement() {
        assertThat(DocumentType.requiredFor(TestCases.project(PermitType.RENOVATION, true)))
                .containsExactlyInAnyOrder(OWNERSHIP_PROOF, PHOTOS, HERITAGE_STATEMENT);
    }
}
