package io.papertrail.enquiry.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

/** A question gets one answer, and only its author can see it. */
class EnquiryTest {

    private static final Instant NOON = Instant.parse("2026-12-31T12:00:00Z");
    private static final Applicant ALICE = new Applicant("alice", "Alice", "alice@paper-trail.example");

    @Test
    void aNewEnquiryIsOpenAndHasAReadableReference() {
        var enquiry = Enquiry.submit(42, ALICE, "Shed", "Do I need a permit?", NOON);

        assertThat(enquiry.id()).isNotNull();
        assertThat(enquiry.reference()).isEqualTo("EN-2026-000042");
        assertThat(enquiry.applicant()).isEqualTo(ALICE);
        assertThat(enquiry.subject()).isEqualTo("Shed");
        assertThat(enquiry.question()).isEqualTo("Do I need a permit?");
        assertThat(enquiry.submittedAt()).isEqualTo(NOON);
        assertThat(enquiry.status()).isEqualTo(EnquiryStatus.OPEN);
        assertThat(enquiry.answer()).isEmpty();
        assertThat(enquiry.belongsTo("alice")).isTrue();
        assertThat(enquiry.belongsTo("bob")).isFalse();
    }

    @Test
    void anAnswerIsRecordedWithItsAuthor() {
        var enquiry = Enquiry.submit(1, ALICE, "Shed", "Do I need a permit?", NOON);

        enquiry.answer("No, not below 15 square metres.", "carol", NOON.plusSeconds(60));

        assertThat(enquiry.status()).isEqualTo(EnquiryStatus.ANSWERED);
        assertThat(enquiry.answer()).contains("No, not below 15 square metres.");
        assertThat(enquiry.answeredBy()).contains("carol");
        assertThat(enquiry.answeredAt()).contains(NOON.plusSeconds(60));
    }

    @Test
    void anAnswerIsFinal() {
        var enquiry = Enquiry.submit(1, ALICE, "Shed", "Do I need a permit?", NOON);
        enquiry.answer("No, you don't.", "carol", NOON);

        assertThatThrownBy(() -> enquiry.answer("Yes, you do.", "cathy", NOON))
                .hasMessage("This enquiry already has an answer.");
        assertThat(enquiry.answer()).contains("No, you don't.");
    }

    @Test
    void withoutAnEmailAddressThereIsNowhereToSendTheAnswer() {
        var unreachable = new Applicant("alice", "Alice", null);

        assertThatThrownBy(() -> Enquiry.submit(1, unreachable, "Shed", "Do I need a permit?", NOON))
                .hasMessageContaining("email address");
    }
}
