package io.papertrail.applicant.domain;

import static io.papertrail.applicant.domain.TestProfiles.ALICE;
import static io.papertrail.applicant.domain.TestProfiles.NOW;
import static io.papertrail.applicant.domain.TestProfiles.TODAY;
import static io.papertrail.applicant.domain.TestProfiles.details;
import static io.papertrail.applicant.domain.TestProfiles.submitted;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The life of a profile: sent, checked, rejected, corrected, verified. */
class ProfileTest {

    @Test
    void aNewProfileWaitsForVerification() {
        var profile = submitted(details());

        assertThat(profile.id()).isNotNull();
        assertThat(profile.reference()).isEqualTo("AP-2026-000007");
        assertThat(profile.status()).isEqualTo(VerificationStatus.IN_VERIFICATION);
        assertThat(profile.attempt()).isEqualTo(1);
        assertThat(profile.submittedAt()).isEqualTo(NOW);
        assertThat(profile.decidedAt()).isEmpty();
    }

    @Test
    void theSameDocumentAlwaysLooksTheSame() {
        assertThat(details().documentNumber()).isEqualTo("ID482913");
    }

    @Test
    void theAutomaticCheckVerifiesWithoutAClerk() {
        var profile = submitted(details());

        profile.verify(NOW.plusSeconds(1));

        assertThat(profile.status()).isEqualTo(VerificationStatus.VERIFIED);
        assertThat(profile.checkedBy()).isEmpty();
        assertThat(profile.decidedAt()).contains(NOW.plusSeconds(1));
    }

    @Test
    void aClerkWhoConfirmsIsRemembered() {
        var profile = submitted(details());

        profile.confirmIdentity("carol");

        assertThat(profile.checkedBy()).contains("carol");
        assertThat(profile.status()).as("the process activates the applicant").isEqualTo(
                VerificationStatus.IN_VERIFICATION);
    }

    @Test
    void aRejectionKeepsItsReasonAndAuthor() {
        var profile = submitted(details());

        profile.reject("  The document is not readable. ", "carol", NOW);

        assertThat(profile.status()).isEqualTo(VerificationStatus.REJECTED);
        assertThat(profile.rejectionReason()).contains("The document is not readable.");
        assertThat(profile.checkedBy()).contains("carol");
        assertThat(profile.decidedAt()).contains(NOW);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "   ")
    void nobodyIsRejectedWithoutAReason(String reason) {
        var profile = submitted(details());

        assertThatThrownBy(() -> profile.reject(reason, "carol", NOW)).hasMessageContaining("Tell the applicant why");
        assertThat(profile.status()).isEqualTo(VerificationStatus.IN_VERIFICATION);
    }

    @Test
    void afterARejectionTheVerificationStartsOver() {
        var profile = submitted(details());
        profile.record(new PreCheck(Set.of(Finding.NAME_DIFFERS)));
        assertThat(profile.findings()).containsExactly(Finding.NAME_DIFFERS);
        profile.reject("The document is not readable.", "carol", NOW);
        var later = NOW.plusSeconds(3600);
        var corrected = details("Alice Applicant", LocalDate.of(1988, 4, 13), DocumentType.PASSPORT);

        profile.resubmit(ALICE, corrected, later);

        assertThat(profile.status()).isEqualTo(VerificationStatus.IN_VERIFICATION);
        assertThat(profile.attempt()).isEqualTo(2);
        assertThat(profile.details()).isEqualTo(corrected);
        assertThat(profile.submittedAt()).isEqualTo(later);
        assertThat(profile.findings()).isEmpty();
        assertThat(profile.rejectionReason()).isEmpty();
        assertThat(profile.checkedBy()).isEmpty();
        assertThat(profile.decidedAt()).isEmpty();
    }

    @Test
    void detailsCannotChangeWhileSomeoneChecksThem() {
        var profile = submitted(details());

        assertThatThrownBy(() -> profile.resubmit(ALICE, details(), NOW)).hasMessageContaining("already checking");
    }

    @Test
    void aVerifiedApplicantHasNothingLeftToDo() {
        var profile = submitted(details());
        profile.verify(NOW);

        assertThatThrownBy(() -> profile.resubmit(ALICE, details(), NOW)).hasMessageContaining("already verified");
    }

    @Test
    void aDecisionIsFinal() {
        var profile = submitted(details());
        profile.verify(NOW);

        assertThatThrownBy(() -> profile.confirmIdentity("carol")).hasMessageContaining("already decided");
        assertThatThrownBy(() -> profile.verify(NOW)).hasMessageContaining("already decided");
        assertThatThrownBy(() -> profile.reject("Changed my mind.", "carol", NOW))
                .hasMessageContaining("already decided");
        assertThat(profile.status()).isEqualTo(VerificationStatus.VERIFIED);
    }

    @Test
    void nobodyIsBornTodayOrLater() {
        var bornToday = details("Alice Applicant", TODAY, DocumentType.PASSPORT);

        assertThatThrownBy(() -> submitted(bornToday)).hasMessageContaining("in the past");
    }

    @Test
    void withoutAnEmailAddressWeCannotReachTheApplicant() {
        var unreachable = new Account("alice", "Alice Applicant", null);

        assertThatThrownBy(() -> Profile.submit(1, unreachable, details(), NOW)).hasMessageContaining("email address");
    }
}
