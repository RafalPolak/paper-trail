package io.papertrail.shared;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Writes dates the way people at the permit office read them. Only for texts, the system itself uses UTC. */
@Component
public class OfficeTime {

    private final DateTimeFormatter format;

    public OfficeTime(@Value("${papertrail.time-zone}") ZoneId zone) {
        this.format = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy 'at' HH:mm", Locale.UK).withZone(zone);
    }

    public String format(Instant moment) {
        return format.format(moment);
    }
}
