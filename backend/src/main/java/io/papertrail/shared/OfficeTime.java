package io.papertrail.shared;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Writes dates the way people at the permit office read them. Only for texts, the system itself uses UTC. */
@Component
public class OfficeTime {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.UK);

    private final DateTimeFormatter format;

    public OfficeTime(@Value("${papertrail.time-zone}") ZoneId zone) {
        this.format = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy 'at' HH:mm", Locale.UK).withZone(zone);
    }

    /** The day it is at the permit office at this moment. */
    public LocalDate dateOf(Instant moment) {
        return LocalDate.ofInstant(moment, format.getZone());
    }

    public String format(LocalDate day) {
        return DAY.format(day);
    }

    public String format(Instant moment) {
        return format.format(moment);
    }
}
