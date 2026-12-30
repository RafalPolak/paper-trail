package io.papertrail.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The way of the money: paid, booked, and perhaps returned. */
class PaymentTest {

    private static final Instant NOW = Instant.parse("2026-06-15T12:00:00Z");

    private final Payment payment = new Payment(UUID.randomUUID(), 148, NOW);

    @Test
    void aNewPaymentIsNeitherConfirmedNorBooked() {
        assertThat(payment.amount()).isEqualTo(148);
        assertThat(payment.paidAt()).isEqualTo(NOW);
        assertThat(payment.receipt()).isNull();
        assertThat(payment.bookedAt()).isEmpty();
        assertThat(payment.refundedAt()).isEmpty();
    }

    @Test
    void everyStepKeepsItsOwnTime() {
        payment.confirm("receipt-1");
        payment.book(NOW.plusSeconds(1));
        payment.refund(NOW.plusSeconds(2));

        assertThat(payment.receipt()).isEqualTo("receipt-1");
        assertThat(payment.paidAt()).isEqualTo(NOW);
        assertThat(payment.bookedAt()).contains(NOW.plusSeconds(1));
        assertThat(payment.refundedAt()).contains(NOW.plusSeconds(2));
    }
}
