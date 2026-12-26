package io.papertrail.monitoring.internal;

import io.papertrail.monitoring.CaseNames;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/** Collects the names of cases from all modules. */
@Component
class CaseDirectory {

    private final List<CaseNames> modules;

    CaseDirectory(List<CaseNames> modules) {
        this.modules = modules;
    }

    Map<String, String> namesOf(Collection<Optional<String>> businessKeys) {
        var caseIds = businessKeys.stream()
                .flatMap(Optional::stream)
                .flatMap(CaseDirectory::toId)
                .collect(Collectors.toSet());
        var names = new HashMap<String, String>();
        modules.forEach(module -> names.putAll(module.namesOf(caseIds)));
        return names;
    }

    /** Our own cases always have such an ID. Whatever else the engine runs stays without a name. */
    private static Stream<UUID> toId(String businessKey) {
        try {
            return Stream.of(UUID.fromString(businessKey));
        } catch (IllegalArgumentException notOneOfOurCases) {
            return Stream.empty();
        }
    }
}
