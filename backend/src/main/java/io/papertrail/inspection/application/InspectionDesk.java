package io.papertrail.inspection.application;

import static io.papertrail.workflow.ProcessMessage.REMEDIATION_COMPLETED;

import io.papertrail.identity.CurrentUser;
import io.papertrail.inspection.domain.Outcome;
import io.papertrail.inspection.domain.Visit;
import io.papertrail.inspection.domain.Visits;
import io.papertrail.notification.Notifications.Email;
import io.papertrail.notification.Notifications;
import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.PermitCase;
import io.papertrail.permit.PermitCases;
import io.papertrail.shared.OfficeTime;
import io.papertrail.shared.ProblemException;
import io.papertrail.shared.RetryOnConflict;
import io.papertrail.timeline.Timeline;
import io.papertrail.workflow.Processes;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Everything people and the process do with visits to a site. */
@Service
@Transactional
public class InspectionDesk {

    private static final Logger LOG = LoggerFactory.getLogger(InspectionDesk.class);

    private final PermitCases permitCases;
    private final Visits visits;
    private final Processes processes;
    private final Notifications notifications;
    private final Timeline timeline;
    private final OfficeTime officeTime;
    private final Clock clock;

    InspectionDesk(
            PermitCases permitCases,
            Visits visits,
            Processes processes,
            Notifications notifications,
            Timeline timeline,
            OfficeTime officeTime,
            Clock clock) {
        this.permitCases = permitCases;
        this.visits = visits;
        this.processes = processes;
        this.notifications = notifications;
        this.timeline = timeline;
        this.officeTime = officeTime;
        this.clock = clock;
    }

    // ---- Staff

    /** Whoever sets the date also makes the visit. */
    public void schedule(UUID applicationId, Instant visitAt, String inspector) {
        var number = findAll(applicationId).size() + 1;
        visits.save(Visit.schedule(applicationId, number, inspector, visitAt, clock.instant()));
        timeline.record(applicationId.toString(), "VISIT_SCHEDULED", inspector);
    }

    /** The process keeps the new team. Here it only becomes part of the history. */
    public void reassign(UUID applicationId, String supervisor) {
        timeline.record(applicationId.toString(), "INSPECTION_REASSIGNED", supervisor);
    }

    /** Writes down what the inspector found on their latest visit. */
    public void record(
            UUID applicationId, Outcome outcome, String report, boolean structuralConcern, boolean safetyHazard) {
        var visit = latest(applicationId);
        visit.record(outcome, report, structuralConcern, safetyHazard, clock.instant());
        timeline.record(applicationId.toString(), "VISIT_RECORDED", visit.inspector());
    }

    /** @return the result, which the engineer may have changed */
    public Outcome review(UUID applicationId, boolean safe, String assessment, String engineer) {
        var visit = latest(applicationId);
        visit.review(safe, assessment, engineer, clock.instant());
        timeline.record(applicationId.toString(), "STRUCTURE_REVIEWED", engineer);
        return visit.outcome().orElseThrow();
    }

    // ---- Applicants

    @RetryOnConflict
    public void completeRemediation(UUID applicationId, String username) {
        if (permitCases.getOwn(applicationId, username).status() != ApplicationStatus.AWAITING_REMEDIATION) {
            throw ProblemException.conflict("NOTHING_TO_REPAIR", "We aren't waiting for repairs right now.");
        }
        timeline.record(applicationId.toString(), "REPAIRS_REPORTED", username);
        processes.deliver(REMEDIATION_COMPLETED, applicationId.toString(), username);
    }

    // ---- Applicants and case staff

    @Transactional(readOnly = true)
    public List<Visit> findVisible(UUID applicationId, CurrentUser user) {
        return findAll(permitCases.getVisible(applicationId, user).id());
    }

    // ---- The process, in the background

    /** Does nothing if the visit is already over. */
    public void announceVisit(UUID applicationId) {
        var visit = latest(applicationId);
        if (visit.isRecorded()) {
            LOG.info("Case {}: visit {} isn't announced, it is already over", applicationId, visit.number());
            return;
        }
        var permitCase = getCase(applicationId);
        notifications.send(new Email(
                "visit-scheduled:" + visit.id(),
                permitCase.applicant().email(),
                "An inspector visits you for " + permitCase.reference(),
                """
                Hello %s,

                an inspector comes to %s on %s.

                Please make sure that someone can let them in.

                Paper Trail permit office
                """.formatted(
                        permitCase.applicant().name(),
                        permitCase.project().siteAddress(),
                        officeTime.format(visit.visitAt()))));
    }

    /** Does nothing if the applicant was faster than this email. */
    public void requestRepairs(UUID applicationId) {
        var permitCase = getCase(applicationId);
        if (permitCase.status() != ApplicationStatus.AWAITING_REMEDIATION) {
            LOG.info("Case {}: no request for repairs, the applicant was faster", applicationId);
            return;
        }
        var visit = latest(applicationId);
        notifications.send(new Email(
                "repairs-requested:" + visit.id(),
                permitCase.applicant().email(),
                "Something has to be repaired for " + permitCase.reference(),
                """
                Hello %s,

                our inspector visited %s and found something you have to repair first:

                %s

                Sign in and tell us when the repairs are done. An inspector then comes again.

                Paper Trail permit office
                """.formatted(
                        permitCase.applicant().name(),
                        permitCase.project().siteAddress(),
                        visit.report().orElseThrow())));
    }

    /** The case waits until this is sent. Nobody may overlook a hazard. */
    public void notifyFireDepartment(UUID applicationId) {
        var permitCase = getCase(applicationId);
        var visit = latest(applicationId);
        notifications.send(new Email(
                "safety-hazard:" + visit.id(),
                notifications.mailboxOf("fire-department"),
                "Safety hazard at " + permitCase.project().siteAddress(),
                """
                Our inspector reported a safety hazard on %s.

                %s

                Reference: %s
                """.formatted(
                        officeTime.format(visit.visitAt()),
                        visit.report().orElseThrow(),
                        permitCase.reference())));
    }

    // ----

    @Transactional(readOnly = true)
    public List<Visit> findAll(UUID applicationId) {
        return visits.findByApplicationIdOrderByNumber(applicationId);
    }

    @Transactional(readOnly = true)
    public Visit latest(UUID applicationId) {
        return findAll(applicationId).getLast();
    }

    private PermitCase getCase(UUID applicationId) {
        return permitCases.findCase(applicationId).orElseThrow();
    }
}
