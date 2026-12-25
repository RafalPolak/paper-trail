package io.papertrail.permit.domain;

import static io.papertrail.permit.ApplicationStatus.AWAITING_DECISION;
import static io.papertrail.permit.ApplicationStatus.AWAITING_DOCUMENTS;
import static io.papertrail.permit.ApplicationStatus.AWAITING_INSPECTION;
import static io.papertrail.permit.ApplicationStatus.AWAITING_REMEDIATION;
import static io.papertrail.permit.ApplicationStatus.DRAFT;
import static io.papertrail.permit.ApplicationStatus.IN_DOCUMENT_CHECK;
import static io.papertrail.permit.ApplicationStatus.IN_REVIEW;
import static io.papertrail.permit.ApplicationStatus.REJECTED_INCOMPLETE;
import static io.papertrail.permit.ApplicationStatus.SUBMITTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.PermitType;
import io.papertrail.permit.ProjectData;
import io.papertrail.permit.Region;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class PermitApplicationTest {

    private static final Instant NOW = Instant.parse("2026-06-15T12:00:00Z");
    private static final Contact ALICE = new Contact("alice", "Alice", "alice@paper-trail.example");
    private static final ProjectData SHED = project("A garden shed.");

    private final PermitApplication application = PermitApplication.draft(12, ALICE, SHED, NOW);

    @Test
    void aNewApplicationIsADraftWithAReadableReference() {
        assertThat(application.reference()).isEqualTo("PT-2026-000012");
        assertThat(application.status()).isEqualTo(DRAFT);
        assertThat(application.createdAt()).isEqualTo(NOW);
        assertThat(application.belongsTo("alice")).isTrue();
        assertThat(application.belongsTo("bob")).isFalse();
    }

    @Test
    void aDraftCanChange() {
        application.change(project("A bigger garden shed."));

        assertThat(application.project().description()).isEqualTo("A bigger garden shed.");
    }

    @Test
    void aSubmittedApplicationIsFixed() {
        application.submit();

        assertThat(application.status()).isEqualTo(SUBMITTED);
        assertThatThrownBy(() -> application.change(SHED)).hasMessageContaining("already submitted");
        assertThatThrownBy(application::submit).hasMessageContaining("already submitted");
    }

    @Test
    void documentsCanGoBackAndForthBeforeTheReview() {
        passThrough(SUBMITTED, IN_DOCUMENT_CHECK, AWAITING_DOCUMENTS, IN_DOCUMENT_CHECK, IN_REVIEW);

        assertThat(application.status()).isEqualTo(IN_REVIEW);
    }

    @Test
    void aSiteIsInspectedUntilItIsInOrder() {
        passThrough(
                SUBMITTED,
                IN_DOCUMENT_CHECK,
                IN_REVIEW,
                AWAITING_INSPECTION,
                AWAITING_REMEDIATION,
                AWAITING_INSPECTION,
                AWAITING_DECISION);

        assertThat(application.status()).isEqualTo(AWAITING_DECISION);
    }

    @Test
    void repairsThatNeverHappenAreDecidedOn() {
        passThrough(
                SUBMITTED,
                IN_DOCUMENT_CHECK,
                IN_REVIEW,
                AWAITING_INSPECTION,
                AWAITING_REMEDIATION,
                AWAITING_DECISION);

        assertThat(application.status()).isEqualTo(AWAITING_DECISION);
    }

    @Test
    void anApplicationCanFailWithAndWithoutWaitingForDocuments() {
        passThrough(SUBMITTED, IN_DOCUMENT_CHECK, AWAITING_DOCUMENTS, REJECTED_INCOMPLETE);
        assertThat(application.status()).isEqualTo(REJECTED_INCOMPLETE);

        var other = PermitApplication.draft(13, ALICE, SHED, NOW);
        other.submit();
        other.moveTo(IN_DOCUMENT_CHECK);
        other.moveTo(REJECTED_INCOMPLETE);
        assertThat(other.status()).isEqualTo(REJECTED_INCOMPLETE);
    }

    @Test
    void aModelThatSkipsAStepIsStopped() {
        application.submit();

        assertThatThrownBy(() -> application.moveTo(IN_REVIEW))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("PT-2026-000012 can't go from SUBMITTED to IN_REVIEW");
        assertThat(application.status()).isEqualTo(SUBMITTED);
    }

    @Test
    void withoutAnEmailAddressWeCannotReachTheApplicant() {
        var unreachable = new Contact("alice", "Alice", null);

        assertThatThrownBy(() -> PermitApplication.draft(1, unreachable, SHED, NOW))
                .hasMessageContaining("email address");
    }

    private void passThrough(ApplicationStatus... path) {
        for (var status : path) {
            application.moveTo(status);
        }
    }

    private static ProjectData project(String description) {
        return new ProjectData(PermitType.NEW_BUILDING, "12 Mill Lane", Region.NORTH, description, 5_000, false, false);
    }
}
