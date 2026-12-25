package io.papertrail.permit.adapter.in.demo;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.papertrail.permit.application.PermitDesk;
import io.papertrail.permit.domain.PermitApplication;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DemoPermitsTest {

    private final PermitDesk desk = mock();

    @Test
    void submitsAnApplicationForAlice() {
        var draft = mock(PermitApplication.class);
        var id = UUID.randomUUID();
        when(draft.id()).thenReturn(id);
        when(desk.draft(any(), any())).thenReturn(draft);

        new DemoPermits(desk).run(null);

        verify(desk).submit(id, "alice");
    }

    @Test
    void addsNothingAfterARestart() {
        when(desk.findOwn("alice")).thenReturn(List.of(mock(PermitApplication.class)));

        new DemoPermits(desk).run(null);

        verify(desk, never()).draft(any(), any());
    }
}
