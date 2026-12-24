package io.papertrail.support;

import java.time.Instant;
import java.util.Date;

/** Stands in for the {@code sla} bean in process tests, with the same answer for every deadline. */
public class FixedSla {

    public static final Date DUE = Date.from(Instant.parse("2030-01-01T00:00:00Z"));

    public String duration(String name) {
        return "P1D";
    }

    public Date dueDate(String name) {
        return DUE;
    }
}
