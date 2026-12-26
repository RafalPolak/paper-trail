package io.papertrail.permit.application;

import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.PermitCase;
import io.papertrail.permit.PermitCases;
import io.papertrail.permit.domain.PermitApplication;
import io.papertrail.permit.domain.PermitApplications;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Answers other modules' questions about applications. */
@Service
@Transactional(readOnly = true)
class PermitRegister implements PermitCases {

    private final PermitApplications applications;

    PermitRegister(PermitApplications applications) {
        this.applications = applications;
    }

    @Override
    public Optional<PermitCase> findCase(UUID applicationId) {
        return applications.findById(applicationId).map(PermitApplication::toCase);
    }

    @Override
    public List<PermitCase> findCases(Collection<UUID> applicationIds) {
        return toCases(applications.findByIdIn(applicationIds));
    }

    @Override
    public Page findSubmitted(boolean open, int page, int size) {
        var statuses = Arrays.stream(ApplicationStatus.values())
                .filter(status -> status != ApplicationStatus.DRAFT && status.isOpen() == open)
                .toList();
        return new Page(
                toCases(applications.findByStatus(statuses, page * size, size)),
                applications.countByStatusIn(statuses));
    }

    @Override
    public List<PermitCase> findExpiring(LocalDate from, LocalDate until) {
        return toCases(applications.findExpiring(from, until));
    }

    private static List<PermitCase> toCases(List<PermitApplication> found) {
        return found.stream().map(PermitApplication::toCase).toList();
    }
}
