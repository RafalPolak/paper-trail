package io.papertrail.appeal.application;

import static io.papertrail.workflow.ProcessMessage.APPEAL_FILED;
import static io.papertrail.workflow.ProcessMessage.APPEAL_WITHDRAWN;

import io.papertrail.appeal.domain.Appeal;
import io.papertrail.appeal.domain.Appeals;
import io.papertrail.appeal.domain.Outcome;
import io.papertrail.appeal.domain.Panel;
import io.papertrail.appeal.domain.Tally;
import io.papertrail.appeal.domain.Vote;
import io.papertrail.identity.CurrentUser;
import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.Decision;
import io.papertrail.permit.PermitCases;
import io.papertrail.shared.ProblemException;
import io.papertrail.shared.RetryOnConflict;
import io.papertrail.timeline.Timeline;
import io.papertrail.workflow.Processes;
import java.time.Clock;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Everything people and the process do with appeals. */
@Service
@Transactional
@EnableConfigurationProperties(AppealProperties.class)
public class AppealDesk {

    private static final Logger LOG = LoggerFactory.getLogger(AppealDesk.class);

    private final PermitCases permitCases;
    private final Appeals appeals;
    private final AppealProperties properties;
    private final Processes processes;
    private final Timeline timeline;
    private final Clock clock;

    AppealDesk(
            PermitCases permitCases,
            Appeals appeals,
            AppealProperties properties,
            Processes processes,
            Timeline timeline,
            Clock clock) {
        this.permitCases = permitCases;
        this.appeals = appeals;
        this.properties = properties;
        this.processes = processes;
        this.timeline = timeline;
        this.clock = clock;
    }

    // ---- Applicants

    @RetryOnConflict
    public void file(UUID applicationId, String grounds, String username) {
        if (permitCases.getOwn(applicationId, username).status() != ApplicationStatus.REJECTED) {
            throw ProblemException.conflict("NOT_APPEALABLE", "You can't appeal right now.");
        }
        appeals.save(new Appeal(applicationId, grounds, clock.instant()));
        timeline.record(applicationId.toString(), "APPEAL_FILED", username);
        processes.deliver(APPEAL_FILED, applicationId.toString(), username);
    }

    /** Whoever is working on the appeal loses their task. */
    @RetryOnConflict
    public void withdraw(UUID applicationId, String username) {
        if (permitCases.getOwn(applicationId, username).status() != ApplicationStatus.IN_APPEAL) {
            throw ProblemException.conflict("NO_OPEN_APPEAL", "There is no open appeal that you could withdraw.");
        }
        processes.deliver(APPEAL_WITHDRAWN, applicationId.toString(), username);
    }

    // ---- Applicants and case staff

    @Transactional(readOnly = true)
    public Optional<Appeal> findVisible(UUID applicationId, CurrentUser user) {
        return find(permitCases.getVisible(applicationId, user).id());
    }

    // ---- Clerks, panel and chair

    /** @param reason only needed if the appeal is not admissible. The applicant reads it. */
    public void check(UUID applicationId, boolean admissible, String reason, String clerk) {
        if (admissible) {
            get(applicationId).admit(clerk);
        } else {
            get(applicationId).refuse(reason, clerk);
        }
        timeline.recordInternally(applicationId.toString(), "ADMISSIBILITY_CHECKED", clerk);
    }

    /** The timeline shows that someone voted, but not how. That stays secret until the end. */
    public Tally vote(UUID applicationId, Vote vote, String reason, String member) {
        var tally = get(applicationId).vote(member, vote, reason, clock.instant());
        timeline.recordInternally(applicationId.toString(), "VOTE_CAST", member);
        return tally;
    }

    public void decideAsChair(UUID applicationId, String reason, String chair) {
        get(applicationId).decideAsChair(chair, reason);
        timeline.recordInternally(applicationId.toString(), "CHAIR_DECIDED", chair);
    }

    // ---- The process

    /** @return the usernames of the members. Each of them gets a task. */
    public Set<String> assemblePanel(UUID applicationId) {
        var decidedBefore = permitCases.getSubmitted(applicationId).decision().stream()
                .flatMap(AppealDesk::peopleBehind)
                .collect(Collectors.toSet());
        var members = Panel.choose(properties.board(), decidedBefore, appeals.count());
        get(applicationId).assemblePanel(members);
        timeline.record(applicationId.toString(), "PANEL_ASSEMBLED", Timeline.SYSTEM);
        LOG.info("Case {}: the panel is {}, not allowed are {}", applicationId, members, decidedBefore);
        return members;
    }

    private static Stream<String> peopleBehind(Decision decision) {
        return Stream.of(decision.decidedBy(), decision.signedBy()).filter(Objects::nonNull);
    }

    /** Whoever decided, the applicant learns about it from here on. */
    public void conclude(UUID applicationId, Outcome outcome) {
        get(applicationId).conclude(outcome, clock.instant());
        timeline.record(applicationId.toString(), "APPEAL_" + outcome, Timeline.SYSTEM);
    }

    // ----

    /** For tasks and letters, which have already checked who is asking. */
    @Transactional(readOnly = true)
    public Appeal get(UUID applicationId) {
        return find(applicationId).orElseThrow();
    }

    private Optional<Appeal> find(UUID applicationId) {
        return appeals.findById(applicationId);
    }
}
