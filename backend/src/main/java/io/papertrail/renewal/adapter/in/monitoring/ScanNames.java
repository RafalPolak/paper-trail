package io.papertrail.renewal.adapter.in.monitoring;

import io.papertrail.monitoring.CaseNames;
import io.papertrail.renewal.application.RenewalDesk;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** A search for expiring permits has no reference, so its start has to do. */
@Component
class ScanNames implements CaseNames {

    private final RenewalDesk desk;

    ScanNames(RenewalDesk desk) {
        this.desk = desk;
    }

    @Override
    public Map<String, String> namesOf(Set<UUID> caseIds) {
        return desk.findScans(caseIds).stream()
                .collect(Collectors.toMap(scan -> scan.id().toString(), desk::nameOf));
    }
}
