package io.papertrail.applicant.adapter.in.demo;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.papertrail.applicant.application.ApplicantDesk;
import io.papertrail.applicant.domain.Profile;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Demo data appears once, however often the backend starts. */
class DemoApplicantsTest {

    private final ApplicantDesk desk = mock();

    @Test
    void registersBothDemoApplicants() {
        when(desk.findOwn("alice")).thenReturn(Optional.empty());

        new DemoApplicants(desk).run(null);

        verify(desk, times(2)).submit(any(), any());
    }

    @Test
    void changesNothingAfterARestart() {
        when(desk.findOwn("alice")).thenReturn(Optional.of(mock(Profile.class)));

        new DemoApplicants(desk).run(null);

        verify(desk, never()).submit(any(), any());
    }
}
