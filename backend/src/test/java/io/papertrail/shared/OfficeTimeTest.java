package io.papertrail.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

/** Dates in emails are those of the office, whatever the time zone of the server. */
class OfficeTimeTest {

    private final OfficeTime officeTime = new OfficeTime(ZoneId.of("Europe/Berlin"));

    @Test
    void theDayChangesAtMidnightInTheOffice() {
        var day = officeTime.dateOf(Instant.parse("2026-06-15T22:30:00Z"));

        assertThat(day).isEqualTo(LocalDate.of(2026, 6, 16));
        assertThat(officeTime.format(day)).isEqualTo("16 June 2026");
    }

    @Test
    void datesAreWrittenInLocalTimeInSummerAndWinter() {
        assertThat(officeTime.format(Instant.parse("2026-07-01T08:30:00Z")))
                .isEqualTo("Wednesday, 1 July 2026 at 10:30");
        assertThat(officeTime.format(Instant.parse("2026-12-01T08:30:00Z")))
                .isEqualTo("Tuesday, 1 December 2026 at 09:30");
    }
}
