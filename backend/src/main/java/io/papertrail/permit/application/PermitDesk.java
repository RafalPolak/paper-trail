package io.papertrail.permit.application;

import static io.papertrail.workflow.ProcessMessage.PERMIT_APPLICATION_SUBMITTED;

import io.papertrail.applicant.Applicants;
import io.papertrail.notification.Notifications;
import io.papertrail.notification.Notifications.Email;
import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.PermitCase;
import io.papertrail.permit.PermitCases;
import io.papertrail.permit.ProjectData;
import io.papertrail.permit.domain.Contact;
import io.papertrail.permit.domain.PermitApplication;
import io.papertrail.permit.domain.PermitApplications;
import io.papertrail.shared.ProblemException;
import io.papertrail.timeline.Timeline;
import io.papertrail.workflow.Processes;
import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Everything people and the process do with permit applications. */
@Service
@Transactional
public class PermitDesk implements PermitCases {

    private final PermitApplications applications;
    private final Applicants applicants;
    private final Processes processes;
    private final Notifications notifications;
    private final Timeline timeline;
    private final Clock clock;

    PermitDesk(
            PermitApplications applications,
            Applicants applicants,
            Processes processes,
            Notifications notifications,
            Timeline timeline,
            Clock clock) {
        this.applications = applications;
        this.applicants = applicants;
        this.processes = processes;
        this.notifications = notifications;
        this.timeline = timeline;
        this.clock = clock;
    }

    public PermitApplication draft(Contact applicant, ProjectData project) {
        return applications.save(
                PermitApplication.draft(applications.nextNumber(), applicant, project, clock.instant()));
    }

    public PermitApplication change(UUID applicationId, ProjectData project, String username) {
        var application = getOwn(applicationId, username);
        application.change(project);
        return application;
    }

    /** Hands in the application and starts its process. Both happen, or neither. */
    public void submit(UUID applicationId, String username) {
        var application = getOwn(applicationId, username);
        if (!applicants.isVerified(username)) {
            throw ProblemException.conflict(
                    "NOT_VERIFIED", "We need to verify your identity first. Open \"My profile\" to get started.");
        }
        application.submit();
        timeline.record(applicationId.toString(), "APPLICATION_SUBMITTED", username);
        processes.startByMessage(
                PERMIT_APPLICATION_SUBMITTED, applicationId.toString(), username, routingValues(application.project()));
    }

    /** What the decision tables need. The project can't change any more, so these copies never get old. */
    private static Map<String, Object> routingValues(ProjectData project) {
        return Map.of(
                "permitType", project.permitType().name(),
                "estimatedCost", project.estimatedCost(),
                "heritageZone", project.heritageZone(),
                "floodZone", project.floodZone(),
                "region", project.region().name());
    }

    /** Called by the process when it passes a milestone. */
    public void reach(UUID applicationId, ApplicationStatus status) {
        applications.findById(applicationId).orElseThrow().moveTo(status);
        timeline.record(applicationId.toString(), status.name(), Timeline.SYSTEM);
    }

    /** Called by the process, in the background. */
    public void sendIncompleteRejection(UUID applicationId) {
        var application = applications.findById(applicationId).orElseThrow();
        notifications.send(new Email(
                "rejected-incomplete:" + applicationId,
                application.applicant().email(),
                "Your application %s was rejected".formatted(application.reference()),
                """
                Hello %s,

                we had to reject your application for %s, because we didn't receive all the documents we need.

                You are welcome to apply again once you have them.

                Paper Trail permit office
                """.formatted(application.applicant().name(), application.project().siteAddress())));
        timeline.record(applicationId.toString(), "REJECTION_SENT", Timeline.SYSTEM);
    }

    /** Called by the process, in the background. Does nothing if an inspector was faster than this email. */
    public void sendDelayNotice(UUID applicationId) {
        var application = applications.findById(applicationId).orElseThrow();
        if (application.status() != ApplicationStatus.AWAITING_INSPECTION) {
            return;
        }
        notifications.send(new Email(
                "inspection-delayed:" + applicationId,
                application.applicant().email(),
                "The inspection for %s takes longer".formatted(application.reference()),
                """
                Hello %s,

                we haven't found a date for the inspection at %s yet. We are sorry about the delay.

                You don't need to do anything. We write to you as soon as there is a date.

                Paper Trail permit office
                """.formatted(application.applicant().name(), application.project().siteAddress())));
    }

    /** Someone else's application looks the same as one that doesn't exist. */
    @Transactional(readOnly = true)
    public PermitApplication getOwn(UUID applicationId, String username) {
        return applications.findById(applicationId)
                .filter(application -> application.belongsTo(username))
                .orElseThrow(() -> ProblemException.notFound(
                        "APPLICATION_NOT_FOUND", "We couldn't find this application."));
    }

    @Transactional(readOnly = true)
    public List<PermitApplication> findOwn(String username) {
        return applications.findByApplicant(username);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PermitCase> findCase(UUID applicationId) {
        return applications.findById(applicationId).map(PermitDesk::toCase);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PermitCase> findCases(Collection<UUID> applicationIds) {
        return applications.findByIdIn(applicationIds).stream().map(PermitDesk::toCase).toList();
    }

    private static PermitCase toCase(PermitApplication application) {
        var applicant = application.applicant();
        return new PermitCase(
                application.id(),
                application.reference(),
                application.status(),
                application.project(),
                new PermitCase.Applicant(applicant.username(), applicant.name(), applicant.email()));
    }
}
