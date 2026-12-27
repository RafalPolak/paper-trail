package io.papertrail.permit;

import io.papertrail.identity.CurrentUser;
import io.papertrail.shared.ProblemException;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Lets other modules look up applications. */
public interface PermitCases {

    record Page(List<PermitCase> cases, long total) {}

    Optional<PermitCase> findCase(UUID applicationId);

    List<PermitCase> findCases(Collection<UUID> applicationIds);

    /**
     * Everything except drafts, newest first.
     *
     * @param open whether to find cases that are still running, or those that are over
     */
    Page findSubmitted(boolean open, int page, int size);

    /** Applications whose permit expires on one of these days, the most urgent first. */
    List<PermitCase> findExpiring(LocalDate from, LocalDate until);

    /** Someone else's application looks the same as one that doesn't exist. */
    default PermitCase getOwn(UUID applicationId, String username) {
        return findCase(applicationId)
                .filter(found -> found.belongsTo(username))
                .orElseThrow(PermitCases::notFound);
    }

    /** For staff. A draft is nobody's business but the applicant's. */
    default PermitCase getSubmitted(UUID applicationId) {
        return findCase(applicationId)
                .filter(found -> found.status() != ApplicationStatus.DRAFT)
                .orElseThrow(PermitCases::notFound);
    }

    /** For pages that applicants and staff share. Staff may have applications of their own, too. */
    default PermitCase getVisible(UUID applicationId, CurrentUser user) {
        return findCase(applicationId)
                .filter(found -> found.belongsTo(user.username())
                        || user.isCaseStaff() && found.status() != ApplicationStatus.DRAFT)
                .orElseThrow(PermitCases::notFound);
    }

    private static ProblemException notFound() {
        return ProblemException.notFound("APPLICATION_NOT_FOUND", "We couldn't find this application.");
    }
}
