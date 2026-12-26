package io.papertrail.permit.adapter.in.monitoring;

import io.papertrail.monitoring.CaseNames;
import io.papertrail.permit.PermitCase;
import io.papertrail.permit.PermitCases;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Applications are known by their reference. */
@Component
class ApplicationNames implements CaseNames {

    private final PermitCases permitCases;

    ApplicationNames(PermitCases permitCases) {
        this.permitCases = permitCases;
    }

    @Override
    public Map<String, String> namesOf(Set<UUID> caseIds) {
        return permitCases.findCases(caseIds).stream()
                .collect(Collectors.toMap(found -> found.id().toString(), PermitCase::reference));
    }
}
