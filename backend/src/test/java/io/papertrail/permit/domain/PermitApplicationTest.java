package io.papertrail.permit.domain;

import static io.papertrail.permit.ApplicationStatus.APPROVED;
import static io.papertrail.permit.ApplicationStatus.AWAITING_DECISION;
import static io.papertrail.permit.ApplicationStatus.AWAITING_DOCUMENTS;
import static io.papertrail.permit.ApplicationStatus.AWAITING_INSPECTION;
import static io.papertrail.permit.ApplicationStatus.AWAITING_PAYMENT;
import static io.papertrail.permit.ApplicationStatus.AWAITING_REMEDIATION;
import static io.papertrail.permit.ApplicationStatus.CANCELLED_UNPAID;
import static io.papertrail.permit.ApplicationStatus.DRAFT;
import static io.papertrail.permit.ApplicationStatus.IN_APPEAL;
import static io.papertrail.permit.ApplicationStatus.IN_DOCUMENT_CHECK;
import static io.papertrail.permit.ApplicationStatus.IN_REVIEW;
import static io.papertrail.permit.ApplicationStatus.REJECTED;
import static io.papertrail.permit.ApplicationStatus.REJECTED_FINAL;
import static io.papertrail.permit.ApplicationStatus.REJECTED_INCOMPLETE;
import static io.papertrail.permit.ApplicationStatus.SUBMITTED;
import static io.papertrail.permit.ApplicationStatus.WITHDRAWN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.Decision;
import io.papertrail.permit.Permit;
import io.papertrail.permit.PermitType;
import io.papertrail.permit.ProjectData;
import io.papertrail.permit.Region;
import io.papertrail.permit.RiskLevel;
import io.papertrail.permit.Terms;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Every allowed change of the status, and that all others are refused. */
class PermitApplicationTest {

    private static final Instant NOW = Instant.parse("2026-06-15T12:00:00Z");
    private static final Contact ALICE = new Contact("alice", "Alice", "alice@paper-trail.example");
    private static final ProjectData SHED = project("A garden shed.");

    private final PermitApplication application = PermitApplication.draft(12, ALICE, SHED, NOW);

    @Test
    void aNewApplicationIsADraftWithAReadableReference() {
        assertThat(application.id()).isNotNull();
        assertThat(application.reference()).isEqualTo("PT-2026-000012");
        assertThat(application.applicant()).isEqualTo(ALICE);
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
        passThrough(
                SUBMITTED, AWAITING_PAYMENT, IN_DOCUMENT_CHECK, AWAITING_DOCUMENTS, IN_DOCUMENT_CHECK, IN_REVIEW);

        assertThat(application.status()).isEqualTo(IN_REVIEW);
    }

    @Test
    void aSiteIsInspectedUntilItIsInOrder() {
        passThrough(
                SUBMITTED,
                AWAITING_PAYMENT,
                IN_DOCUMENT_CHECK,
                IN_REVIEW,
                AWAITING_INSPECTION,
                AWAITING_REMEDIATION,
                AWAITING_INSPECTION,
                IN_REVIEW,
                AWAITING_DECISION);

        assertThat(application.status()).isEqualTo(AWAITING_DECISION);
    }

    @Test
    void repairsThatNeverHappenAreDecidedOn() {
        passThrough(
                SUBMITTED,
                AWAITING_PAYMENT,
                IN_DOCUMENT_CHECK,
                IN_REVIEW,
                AWAITING_INSPECTION,
                AWAITING_REMEDIATION,
                IN_REVIEW,
                AWAITING_DECISION);

        assertThat(application.status()).isEqualTo(AWAITING_DECISION);
    }

    @Test
    void anApplicationCanFailWithAndWithoutWaitingForDocuments() {
        passThrough(SUBMITTED, AWAITING_PAYMENT, IN_DOCUMENT_CHECK, AWAITING_DOCUMENTS, REJECTED_INCOMPLETE);
        assertThat(application.status()).isEqualTo(REJECTED_INCOMPLETE);

        var other = PermitApplication.draft(13, ALICE, SHED, NOW);
        other.submit();
        other.moveTo(AWAITING_PAYMENT);
        other.moveTo(IN_DOCUMENT_CHECK);
        other.moveTo(REJECTED_INCOMPLETE);
        assertThat(other.status()).isEqualTo(REJECTED_INCOMPLETE);
    }

    @Test
    void anApplicationCanBeWithdrawnFromThePaymentUntilTheDecision() {
        assertThat(application.isWithdrawable()).as("a draft").isFalse();
        application.submit();
        for (var step : List.of(
                AWAITING_PAYMENT,
                IN_DOCUMENT_CHECK,
                AWAITING_DOCUMENTS,
                IN_DOCUMENT_CHECK,
                IN_REVIEW,
                AWAITING_INSPECTION,
                AWAITING_REMEDIATION)) {
            application.moveTo(step);
            assertThat(application.isWithdrawable()).as("%s", step).isTrue();
        }
        passThrough(IN_REVIEW, AWAITING_DECISION);
        assertThat(application.isWithdrawable()).as("waiting for a decision").isFalse();
    }

    @Test
    void nothingFollowsOnTheEnd() {
        passThrough(SUBMITTED, AWAITING_PAYMENT, CANCELLED_UNPAID);

        assertThatThrownBy(() -> application.moveTo(IN_DOCUMENT_CHECK)).hasMessageContaining("CANCELLED_UNPAID");
        assertThat(Arrays.stream(ApplicationStatus.values()).filter(status -> !status.isOpen()))
                .containsExactlyInAnyOrder(APPROVED, REJECTED_FINAL, REJECTED_INCOMPLETE, CANCELLED_UNPAID, WITHDRAWN);
    }

    @Test
    void theDecisionIsAnnouncedWhenItIsFinal() {
        passThrough(SUBMITTED, AWAITING_PAYMENT, IN_DOCUMENT_CHECK, IN_REVIEW, AWAITING_DECISION);

        application.decide(true, null, "oscar", NOW);
        assertThat(application.decision()).isPresent();
        assertThat(application.announcedDecision()).isEmpty();
        application.sign(false, "The river is too close.", "sam");
        application.moveTo(REJECTED);

        assertThat(application.announcedDecision()).get().satisfies(decision -> {
            assertThat(decision.approved()).isFalse();
            assertThat(decision.reason()).isEqualTo("The river is too close.");
        });
    }

    @Test
    void anAppealIsPossibleOnlyWhileTheRejectionIsNew() {
        passThrough(SUBMITTED, AWAITING_PAYMENT, IN_DOCUMENT_CHECK, IN_REVIEW, AWAITING_DECISION);
        application.decide(false, "Too high.", "oscar", NOW);
        assertThat(application.appealUntil()).isEmpty();

        application.moveTo(REJECTED);
        application.allowAppeal(NOW.plusSeconds(60));

        assertThat(application.appealUntil()).contains(NOW.plusSeconds(60));
        application.moveTo(IN_APPEAL);
        assertThat(application.appealUntil()).isEmpty();
        assertThat(application.announcedDecision()).as("still what the appeal is about").isPresent();
    }

    @Test
    void anOldRejectionIsNoNewsAfterASuccessfulAppeal() {
        passThrough(SUBMITTED, AWAITING_PAYMENT, IN_DOCUMENT_CHECK, IN_REVIEW, AWAITING_DECISION);
        application.decide(false, "Too high.", "oscar", NOW);
        passThrough(REJECTED, IN_APPEAL, AWAITING_DECISION);
        assertThat(application.announcedDecision()).as("somebody decides again").isEmpty();

        passThrough(REJECTED, IN_APPEAL, APPROVED);

        assertThat(application.announcedDecision()).isEmpty();
    }

    @Test
    void aFinalRejectionStillHasItsReason() {
        passThrough(SUBMITTED, AWAITING_PAYMENT, IN_DOCUMENT_CHECK, IN_REVIEW, AWAITING_DECISION);
        application.decide(false, "Too high.", "oscar", NOW);

        passThrough(REJECTED, REJECTED_FINAL);

        assertThat(application.announcedDecision()).get().extracting(Decision::reason).isEqualTo("Too high.");
    }

    @Test
    void theTermsAreKnownAfterTheClassification() {
        assertThat(application.terms()).isEmpty();

        application.setTerms(new Terms(RiskLevel.MEDIUM, 298));

        assertThat(application.toCase().terms()).contains(new Terms(RiskLevel.MEDIUM, 298));
    }

    @Test
    void aPermitIsValidForAWhile() {
        application.issuePermit(7, LocalDate.of(2026, 6, 15), Period.ofYears(3));

        assertThat(application.toCase().permit())
                .contains(new Permit("BP-2026-000007", LocalDate.of(2026, 6, 15), LocalDate.of(2029, 6, 15)));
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
