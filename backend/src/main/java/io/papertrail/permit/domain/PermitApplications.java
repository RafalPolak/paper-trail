package io.papertrail.permit.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Where applications are kept. */
public interface PermitApplications {

    PermitApplication save(PermitApplication application);

    Optional<PermitApplication> findById(UUID id);

    List<PermitApplication> findByIdIn(Collection<UUID> ids);

    /** Newest first. */
    List<PermitApplication> findByApplicant(String username);

    long nextNumber();
}
