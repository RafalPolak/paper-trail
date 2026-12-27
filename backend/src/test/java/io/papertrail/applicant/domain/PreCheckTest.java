package io.papertrail.applicant.domain;

import static io.papertrail.applicant.domain.TestProfiles.NOW;
import static io.papertrail.applicant.domain.TestProfiles.TODAY;
import static io.papertrail.applicant.domain.TestProfiles.details;
import static io.papertrail.applicant.domain.TestProfiles.submitted;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** What makes the automatic check suspicious, and how much. */
class PreCheckTest {

    private static final LocalDate GROWN_UP = LocalDate.of(1988, 4, 12);

    @Test
    void anOrdinaryApplicantRaisesNoDoubts() {
        var check = check(submitted(details()));

        assertThat(check.findings()).isEmpty();
        assertThat(check.riskScore()).isZero();
        assertThat(check.duplicateSuspected()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"alice applicant", "  Alice   Applicant ", "Álice Applicánt"})
    void smallDifferencesInTheNameDoNotMatter(String name) {
        assertThat(check(submitted(details(name, GROWN_UP, DocumentType.PASSPORT))).findings()).isEmpty();
    }

    @Test
    void anotherNameNeedsAManualCheck() {
        var check = check(submitted(details("Alicia Applicant", GROWN_UP, DocumentType.PASSPORT)));

        assertThat(check.findings()).containsExactly(Finding.NAME_DIFFERS);
        assertThat(check.riskScore()).isEqualTo(30);
        assertThat(check.duplicateSuspected()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"2008-06-15, 0", "2008-06-16, 40"})
    void peopleAreOfAgeFromTheirEighteenthBirthday(LocalDate dateOfBirth, int riskScore) {
        var check = check(submitted(details("Alice Applicant", dateOfBirth, DocumentType.PASSPORT)));

        assertThat(check.riskScore()).isEqualTo(riskScore);
    }

    @Test
    void aDrivingLicenceAloneIsNotEnoughForAManualCheck() {
        var check = check(submitted(details("Alice Applicant", GROWN_UP, DocumentType.DRIVING_LICENCE)));

        assertThat(check.findings()).containsExactly(Finding.WEAK_DOCUMENT);
        assertThat(check.riskScore()).isBetween(1, 29);
    }

    @Test
    void aSecondAttemptIsAlwaysLookedAt() {
        var profile = submitted(details());
        profile.reject("The document is not readable.", "carol", NOW);
        profile.resubmit(TestProfiles.ALICE, details(), NOW);

        var check = check(profile);

        assertThat(check.findings()).containsExactly(Finding.REJECTED_BEFORE);
        assertThat(check.riskScore()).isEqualTo(30);
    }

    @Test
    void risksAddUp() {
        var check = check(submitted(details("Bob", LocalDate.of(2015, 1, 1), DocumentType.DRIVING_LICENCE)));

        assertThat(check.riskScore()).isEqualTo(30 + 40 + 10);
    }

    @ParameterizedTest
    @CsvSource({"true, false, DOCUMENT_IN_USE", "false, true, SAME_PERSON"})
    void signsOfASecondAccountAreADuplicateNotARisk(boolean documentInUse, boolean samePerson, Finding expected) {
        var check = PreCheck.of(submitted(details()), documentInUse, samePerson, TODAY);

        assertThat(check.findings()).containsExactly(expected);
        assertThat(check.duplicateSuspected()).isTrue();
        assertThat(check.riskScore()).isZero();
    }

    private static PreCheck check(Profile profile) {
        return PreCheck.of(profile, false, false, TODAY);
    }
}
