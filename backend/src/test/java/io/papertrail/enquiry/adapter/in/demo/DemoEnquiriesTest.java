package io.papertrail.enquiry.adapter.in.demo;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.papertrail.enquiry.application.EnquiryDesk;
import io.papertrail.enquiry.domain.Enquiry;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Demo data appears once, however often the backend starts. */
class DemoEnquiriesTest {

    private final EnquiryDesk desk = mock();

    @Test
    void fillsAnEmptySystem() {
        new DemoEnquiries(desk).run(null);

        verify(desk, times(3)).submit(any(), anyString(), anyString());
    }

    @Test
    void addsNothingAfterARestart() {
        when(desk.findOwn("alice")).thenReturn(List.of(mock(Enquiry.class)));

        new DemoEnquiries(desk).run(null);

        verify(desk, never()).submit(any(), anyString(), anyString());
    }
}
