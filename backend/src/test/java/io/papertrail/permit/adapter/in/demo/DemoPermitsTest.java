package io.papertrail.permit.adapter.in.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.Permit;
import io.papertrail.permit.application.PermitDesk;
import io.papertrail.permit.domain.PermitApplication;
import io.papertrail.permit.domain.PermitApplications;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** Demo data appears once, however often the backend starts. */
class DemoPermitsTest {

    private final PermitDesk desk = mock();
    private final PermitApplications applications = mock();
    private final Clock clock = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
    private final DemoPermits demo = new DemoPermits(desk, applications, clock);

    @Test
    void submitsAnApplicationForAliceAndAddsTwoOldPermits() {
        var draft = mock(PermitApplication.class);
        var id = UUID.randomUUID();
        when(draft.id()).thenReturn(id);
        when(desk.draft(any(), any())).thenReturn(draft);

        demo.run(null);

        verify(desk).submit(id, "alice");
        var saved = ArgumentCaptor.forClass(PermitApplication.class);
        verify(applications, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).allSatisfy(
                old -> assertThat(old.status()).isEqualTo(ApplicationStatus.APPROVED));
        assertThat(saved.getAllValues().stream().map(old -> old.permit().map(Permit::expiresOn).orElseThrow()))
                .containsExactly(LocalDate.of(2026, 7, 5), LocalDate.of(2026, 7, 25));
    }

    @Test
    void addsNothingAfterARestart() {
        when(desk.findOwn("alice")).thenReturn(List.of(mock(PermitApplication.class)));

        demo.run(null);

        verify(desk, never()).draft(any(), any());
        verify(applications, never()).save(any());
    }
}
