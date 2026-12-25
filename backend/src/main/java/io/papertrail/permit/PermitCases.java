package io.papertrail.permit;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Lets other modules look up applications. */
public interface PermitCases {

    Optional<PermitCase> findCase(UUID applicationId);

    List<PermitCase> findCases(Collection<UUID> applicationIds);
}
