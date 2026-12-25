package io.papertrail.permit.application;

import static io.papertrail.workflow.ProcessMessage.APPLICATION_WITHDRAWN;
import static io.papertrail.workflow.ProcessMessage.PERMIT_APPLICATION_SUBMITTED;

import io.papertrail.applicant.Applicants;
import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.ProjectData;
import io.papertrail.permit.Terms;
import io.papertrail.permit.domain.Contact;
import io.papertrail.permit.domain.PermitApplication;
import io.papertrail.permit.domain.PermitApplications;
import io.papertrail.shared.OfficeTime;
import io.papertrail.shared.ProblemException;
import io.papertrail.shared.RetryOnConflict;
import io.papertrail.timeline.Timeline;
import io.papertrail.workflow.Deadlines;
import io.papertrail.workflow.Processes;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Everything people and the process do with permit applications. */
@Service
@Transactional
@EnableConfigurationProperties(PermitProperties.class)
public class PermitDesk {

    private final PermitApplications applications;
    private final Applicants applicants;
    private final Processes processes;
    private final Timeline timeline;
    private final Deadlines deadlines;
    private final OfficeTime officeTime;
    private final PermitProperties properties;
    private final Clock clock;

    PermitDesk(
            PermitApplications applications,
            Applicants applicants,
            Processes processes,
            Timeline timeline,
            Deadlines deadlines,
            OfficeTime officeTime,
            PermitProperties properties,
            Clock clock) {
        this.applications = applications;
        this.applicants = applicants;
        this.processes = processes;
        this.timeline = timeline;
        this.deadlines = deadlines;
        this.officeTime = officeTime;
        this.properties = properties;
        this.clock = clock;
    }

    // ---- Applicants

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

    /** The process stops everything that is still going on and returns the fee, if it was paid. */
    @RetryOnConflict
    public void withdraw(UUID applicationId, String username) {
        if (!getOwn(applicationId, username).isWithdrawable()) {
            throw ProblemException.conflict("NOT_WITHDRAWABLE", "You can't withdraw this application any more.");
        }
        processes.deliver(APPLICATION_WITHDRAWN, applicationId.toString(), username);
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

    // ---- Case officers and supervisors

    /** @return whether a supervisor has to sign before this counts */
    public boolean decide(UUID applicationId, boolean approved, String reason, String officer) {
        var application = get(applicationId);
        application.decide(approved, reason, officer, clock.instant());
        timeline.recordInternally(applicationId.toString(), "DECISION_MADE", officer);
        return approved && application.terms().orElseThrow().riskLevel().needsSecondSignature();
    }

    public void sign(UUID applicationId, boolean confirmed, String refusal, String supervisor) {
        get(applicationId).sign(confirmed, refusal, supervisor);
        timeline.recordInternally(
                applicationId.toString(), confirmed ? "APPROVAL_SIGNED" : "APPROVAL_REFUSED", supervisor);
    }

    // ---- The process

    public void recordTerms(UUID applicationId, Terms terms) {
        get(applicationId).setTerms(terms);
    }

    /** Called when a process passes a milestone. */
    public void reach(UUID applicationId, ApplicationStatus status) {
        var application = get(applicationId);
        var backInReview = application.status() != ApplicationStatus.IN_DOCUMENT_CHECK;
        application.moveTo(status);
        if (status == ApplicationStatus.REJECTED) {
            application.allowAppeal(deadlines.endOf("appealWindow"));
        }
        // The review starts once. The second time only says that the inspectors are done.
        var type = status == ApplicationStatus.IN_REVIEW && backInReview ? "INSPECTION_FINISHED" : status.name();
        timeline.record(applicationId.toString(), type, Timeline.SYSTEM);
    }

    public void issuePermit(UUID applicationId) {
        get(applicationId)
                .issuePermit(
                        applications.nextPermitNumber(), officeTime.dateOf(clock.instant()), properties.validity());
    }

    private PermitApplication get(UUID applicationId) {
        return applications.findById(applicationId).orElseThrow();
    }
}
