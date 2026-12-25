package io.papertrail.permit.domain;

import io.papertrail.permit.ApplicationStatus;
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

    /** Newest first. */
    List<PermitApplication> findByStatus(Collection<ApplicationStatus> statuses, int offset, int limit);

    long countByStatusIn(Collection<ApplicationStatus> statuses);

    long nextNumber();

    long nextPermitNumber();
}
