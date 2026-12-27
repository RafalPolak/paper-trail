package io.papertrail.payment.adapter.in.demo;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.papertrail.payment.application.PaymentDesk;
import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.PermitCase;
import io.papertrail.permit.PermitCases;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Demo data appears once, however often the backend starts. */
class DemoPaymentsTest {

    private final PaymentDesk desk = mock();
    private final PermitCases permitCases = mock();

    @Test
    void paysForTheFirstApplication() {
        var id = applicationOfAlice(ApplicationStatus.AWAITING_PAYMENT);

        new DemoPayments(desk, permitCases).run(null);

        verify(desk).pay(id, "alice");
    }

    /** Otherwise the backend wouldn't start with a database from before the fee existed. */
    @Test
    void leavesApplicationsAloneThatNeedNoFee() {
        applicationOfAlice(ApplicationStatus.IN_DOCUMENT_CHECK);

        new DemoPayments(desk, permitCases).run(null);

        verify(desk, never()).pay(any(), any());
    }

    private UUID applicationOfAlice(ApplicationStatus status) {
        var id = UUID.randomUUID();
        var permitCase = mock(PermitCase.class);
        when(permitCase.id()).thenReturn(id);
        when(permitCase.status()).thenReturn(status);
        when(permitCase.applicant()).thenReturn(new PermitCase.Applicant("alice", "Alice", "alice@paper-trail.example"));
        when(permitCases.findSubmitted(true, 0, 1)).thenReturn(new PermitCases.Page(List.of(permitCase), 1));
        return id;
    }

    @Test
    void paysNothingAfterARestart() {
        when(desk.hasPayments()).thenReturn(true);

        new DemoPayments(desk, permitCases).run(null);

        verify(desk, never()).pay(any(), any());
    }
}
