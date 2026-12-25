package io.papertrail.permit;

import io.papertrail.tasks.TaskSubject;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Describes tasks about an application in the same way everywhere: by its reference and address. */
@Component
public class PermitTaskSubjects {

    private final PermitCases permitCases;

    PermitTaskSubjects(PermitCases permitCases) {
        this.permitCases = permitCases;
    }

    public Map<String, TaskSubject> of(Set<String> businessKeys) {
        return permitCases.findCases(businessKeys.stream().map(UUID::fromString).toList()).stream()
                .collect(Collectors.toMap(
                        found -> found.id().toString(),
                        found -> new TaskSubject(found.reference(), found.project().siteAddress())));
    }
}
