package io.papertrail.renewal.application;

import static io.papertrail.workflow.ProcessMessage.RENEWAL_SCAN_REQUESTED;

import io.papertrail.applicant.Applicants;
import io.papertrail.cases.CaseNotebook;
import io.papertrail.cases.NoteKind;
import io.papertrail.notification.Notifications.Email;
import io.papertrail.notification.Notifications;
import io.papertrail.notification.UndeliverableException;
import io.papertrail.permit.PermitCase;
import io.papertrail.permit.PermitCases;
import io.papertrail.renewal.domain.Reminder;
import io.papertrail.renewal.domain.Reminders;
import io.papertrail.renewal.domain.RenewalScan;
import io.papertrail.renewal.domain.RenewalScans;
import io.papertrail.shared.OfficeTime;
import io.papertrail.timeline.Timeline;
import io.papertrail.workflow.Processes;
import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Finds permits that expire soon and makes sure that their holders know. */
@Service
@Transactional
@EnableConfigurationProperties(RenewalProperties.class)
public class RenewalDesk {

    private static final Logger LOG = LoggerFactory.getLogger(RenewalDesk.class);

    /** Someone a clerk has to contact, and where that may work. */
    public record Holder(PermitCase permitCase, Optional<String> postalAddress) {}

    private final RenewalScans scans;
    private final Reminders reminders;
    private final PermitCases permitCases;
    private final CaseNotebook caseNotebook;
    private final Applicants applicants;
    private final Processes processes;
    private final Notifications notifications;
    private final Timeline timeline;
    private final OfficeTime officeTime;
    private final RenewalProperties properties;
    private final Clock clock;

    RenewalDesk(
            RenewalScans scans,
            Reminders reminders,
            PermitCases permitCases,
            CaseNotebook caseNotebook,
            Applicants applicants,
            Processes processes,
            Notifications notifications,
            Timeline timeline,
            OfficeTime officeTime,
            RenewalProperties properties,
            Clock clock) {
        this.scans = scans;
        this.reminders = reminders;
        this.permitCases = permitCases;
        this.caseNotebook = caseNotebook;
        this.applicants = applicants;
        this.processes = processes;
        this.notifications = notifications;
        this.timeline = timeline;
        this.officeTime = officeTime;
        this.properties = properties;
        this.clock = clock;
    }

    // ---- Administrators

    public void requestScan(String admin) {
        var scan = scans.save(new RenewalScan(admin, clock.instant()));
        LOG.info("Scan {}: started by {}", scan.id(), admin);
        processes.startByMessage(RENEWAL_SCAN_REQUESTED, scan.id().toString(), admin, Map.of());
    }

    /** Newest first. */
    @Transactional(readOnly = true)
    public List<RenewalScan> latestScans() {
        return scans.findTop20ByOrderByStartedAtDesc();
    }

    @Transactional(readOnly = true)
    public List<RenewalScan> findScans(Collection<UUID> scanIds) {
        return scans.findByIdIn(scanIds);
    }

    public String nameOf(RenewalScan scan) {
        return "Search of " + officeTime.format(officeTime.dateOf(scan.startedAt()));
    }

    // ---- Clerks

    @Transactional(readOnly = true)
    public Holder holderOf(UUID applicationId) {
        var permitCase = permitCases.getSubmitted(applicationId);
        return new Holder(permitCase, applicants.postalAddress(permitCase.applicant().username()));
    }

    /** @param note how the clerk tried it, and with what result */
    public void recordContact(UUID applicationId, boolean reached, String note, String clerk) {
        reminders.findById(applicationId).orElseThrow().recordContact(reached, clock.instant());
        caseNotebook.write(applicationId, NoteKind.RENEWAL_CONTACT, note, clerk);
        timeline.recordInternally(
                applicationId.toString(), reached ? "HOLDER_REACHED" : "HOLDER_NOT_REACHED", clerk);
    }

    // ---- The process

    /** For the daily timer. Nobody has asked for this scan, so it doesn't exist yet. */
    public UUID openScan() {
        var scan = scans.save(new RenewalScan(Timeline.SYSTEM, clock.instant()));
        LOG.info("Scan {}: started by the daily timer", scan.id());
        return scan.id();
    }

    /** Leaves out everybody who already got a reminder, whatever came of it. */
    public List<UUID> findDue(UUID scanId) {
        var today = officeTime.dateOf(clock.instant());
        var expiring = permitCases.findExpiring(today, today.plus(properties.remindBefore())).stream()
                .map(PermitCase::id)
                .toList();
        var reminded = reminders.findByApplicationIdIn(expiring).stream()
                .map(Reminder::applicationId)
                .collect(Collectors.toSet());
        var due = expiring.stream().filter(id -> !reminded.contains(id)).toList();
        var scan = scans.findById(scanId).orElseThrow();
        scan.setFound(due.size());
        LOG.info("Scan {}: {} permits expire soon, {} holders don't know yet", scanId, expiring.size(), due.size());
        if (due.isEmpty()) {
            scan.finish(List.of(), clock.instant());
        }
        return due;
    }

    /**
     * In the background.
     *
     * @return whether the holder is taken care of. If not, their address doesn't work.
     */
    public boolean remind(UUID applicationId, UUID scanId) {
        if (reminders.findById(applicationId).isPresent()) {
            LOG.info("Case {}: another scan has already taken care of this permit", applicationId);
            return true;
        }
        var delivered = send(permitCases.getSubmitted(applicationId));
        reminders.save(new Reminder(applicationId, scanId, delivered, clock.instant()));
        if (delivered) {
            timeline.record(applicationId.toString(), "RENEWAL_REMINDER_SENT", Timeline.SYSTEM);
        } else {
            timeline.recordInternally(applicationId.toString(), "RENEWAL_REMINDER_RETURNED", Timeline.SYSTEM);
        }
        return delivered;
    }

    private boolean send(PermitCase permitCase) {
        var permit = permitCase.permit().orElseThrow();
        try {
            notifications.send(new Email(
                    "renewal-reminder:" + permitCase.id(),
                    permitCase.applicant().email(),
                    "Your permit %s expires soon".formatted(permit.number()),
                    """
                    Hello %s,

                    your permit %s for %s is valid until %s.

                    If you need more time for your project, please apply for a new permit before that day.

                    Paper Trail permit office
                    """.formatted(
                            permitCase.applicant().name(),
                            permit.number(),
                            permitCase.project().siteAddress(),
                            officeTime.format(permit.expiresOn()))));
            return true;
        } catch (UndeliverableException addressDoesNotWork) {
            return false;
        }
    }

    public void finish(UUID scanId) {
        var scan = scans.findById(scanId).orElseThrow();
        scan.finish(reminders.findByScanId(scanId), clock.instant());
        LOG.info("Scan {}: finished, {}", scanId, scan.result().orElseThrow());
    }
}
