package io.papertrail.payment.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.papertrail.payment.domain.Payment;
import io.papertrail.payment.domain.PaymentGateway;
import io.papertrail.payment.domain.Payments;
import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.PermitCase;
import io.papertrail.permit.PermitCases;
import io.papertrail.permit.RiskLevel;
import io.papertrail.permit.Terms;
import io.papertrail.timeline.Timeline;
import io.papertrail.workflow.Processes;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** The order of things matters when money is involved. */
class PaymentDeskTest {

    private static final UUID ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-06-15T12:00:00Z");

    private final PermitCases permitCases = mock();
    private final Payments payments = mock();
    private final PaymentGateway gateway = mock();
    private final Processes processes = mock();
    private final PaymentDesk desk = new PaymentDesk(
            permitCases, payments, gateway, processes, mock(Timeline.class), Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void aliceOwesAFee() {
        var permitCase = mock(PermitCase.class);
        when(permitCase.status()).thenReturn(ApplicationStatus.AWAITING_PAYMENT);
        when(permitCase.terms()).thenReturn(Optional.of(new Terms(RiskLevel.LOW, 148)));
        when(permitCases.getOwn(ID, "alice")).thenReturn(permitCase);
        when(payments.save(any())).then(returnsFirstArg());
    }

    @Test
    void theReceiptIsKeptForARefund() {
        when(gateway.charge(any(), anyLong())).thenReturn("receipt-1");
        desk.pay(ID, "alice");
        var saved = ArgumentCaptor.forClass(Payment.class);
        verify(payments).save(saved.capture());
        var payment = saved.getValue();
        verify(gateway).charge(ID, 148);
        assertThat(payment.paidAt()).isEqualTo(NOW);
        when(payments.findByApplicationId(ID)).thenReturn(Optional.of(payment));

        desk.book(ID);
        assertThat(payment.bookedAt()).contains(NOW);
        assertThat(payment.refundedAt()).isEmpty();
        desk.refund(ID);

        assertThat(payment.refundedAt()).contains(NOW);
        verify(gateway).refund(ID, "receipt-1");
    }

    @Test
    void knowsWhetherAnybodyHasEverPaid() {
        assertThat(desk.hasPayments()).isFalse();
        when(payments.count()).thenReturn(1L);
        assertThat(desk.hasPayments()).isTrue();
    }

    @Test
    void nobodyIsChargedWhenTheProcessRefuses() {
        doThrow(new IllegalStateException("too late")).when(processes).deliver(any(), any(), any());

        assertThatThrownBy(() -> desk.pay(ID, "alice")).hasMessage("too late");

        verify(gateway, never()).charge(any(), anyLong());
    }
}
