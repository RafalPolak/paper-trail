package io.papertrail.applicant.application;

import io.papertrail.applicant.Applicants;
import io.papertrail.applicant.domain.Account;
import io.papertrail.applicant.domain.PersonalDetails;
import io.papertrail.applicant.domain.PreCheck;
import io.papertrail.applicant.domain.Profile;
import io.papertrail.applicant.domain.Profiles;
import io.papertrail.applicant.domain.VerificationStatus;
import io.papertrail.notification.Notifications.Email;
import io.papertrail.notification.Notifications;
import io.papertrail.shared.RetryOnConflict;
import io.papertrail.timeline.Timeline;
import io.papertrail.workflow.Processes;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Everything people and the process do with applicant profiles. */
@Service
@Transactional
public class ApplicantDesk implements Applicants {

    private static final Logger LOG = LoggerFactory.getLogger(ApplicantDesk.class);

    static final String PROCESS = "pt-applicant-verification";

    private final Profiles profiles;
    private final Processes processes;
    private final Notifications notifications;
    private final Timeline timeline;
    private final Clock clock;

    ApplicantDesk(
            Profiles profiles, Processes processes, Notifications notifications, Timeline timeline, Clock clock) {
        this.profiles = profiles;
        this.processes = processes;
        this.notifications = notifications;
        this.timeline = timeline;
        this.clock = clock;
    }

    /**
     * Stores the details and starts their verification. Without any doubts, the process runs to its
     * end right here, and the returned profile is already verified.
     */
    @RetryOnConflict
    public Profile submit(Account account, PersonalDetails details) {
        var now = clock.instant();
        var existing = profiles.findByUsername(account.username());
        existing.ifPresent(profile -> profile.resubmit(account, details, now));
        var profile = existing.orElseGet(
                () -> profiles.save(Profile.submit(profiles.nextNumber(), account, details, now)));
        timeline.record(profile.id().toString(), "PROFILE_SUBMITTED", account.username());
        processes.start(PROCESS, profile.id().toString(), account.username());
        return profile;
    }

    /** Called by the process. */
    public PreCheck preCheck(UUID profileId) {
        var profile = get(profileId);
        var username = profile.account().username();
        var details = profile.details();
        var result = PreCheck.of(
                profile,
                profiles.isDocumentUsedByOthers(details.documentType(), details.documentNumber(), username),
                profiles.isPersonKnownAsOther(details.fullName(), details.dateOfBirth(), username),
                LocalDate.now(clock));
        profile.record(result);
        LOG.info(
                "Case {}: attempt {} has risk score {}, duplicate suspected: {}",
                profileId,
                profile.attempt(),
                result.riskScore(),
                result.duplicateSuspected());
        return result;
    }

    public void confirmIdentity(UUID profileId, String clerk) {
        get(profileId).confirmIdentity(clerk);
        timeline.record(profileId.toString(), "IDENTITY_CONFIRMED", clerk);
    }

    public void rejectIdentity(UUID profileId, String reason, String clerk) {
        get(profileId).reject(reason, clerk, clock.instant());
        timeline.record(profileId.toString(), "IDENTITY_REJECTED", clerk);
    }

    /** Called by the process. */
    public void activate(UUID profileId) {
        get(profileId).verify(clock.instant());
        timeline.record(profileId.toString(), "APPLICANT_VERIFIED", Timeline.SYSTEM);
    }

    /** Called by the process, in the background. */
    public void sendRejection(UUID profileId) {
        var profile = get(profileId);
        notifications.send(new Email(
                "identity-rejected:%s:%d".formatted(profileId, profile.attempt()),
                profile.account().email(),
                "We couldn't verify your identity",
                """
                Hello %s,

                we checked the details you sent us and couldn't confirm your identity:

                %s

                You can correct your details and send them again. Sign in and open "My profile".

                Paper Trail permit office
                """.formatted(profile.account().name(), profile.rejectionReason().orElseThrow())));
        timeline.record(profileId.toString(), "REJECTION_SENT", Timeline.SYSTEM);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isVerified(String username) {
        return findOwn(username).filter(profile -> profile.status() == VerificationStatus.VERIFIED).isPresent();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<String> postalAddress(String username) {
        return findOwn(username)
                .map(Profile::details)
                .map(details -> "%s, %s %s".formatted(details.street(), details.postalCode(), details.city()));
    }

    @Transactional(readOnly = true)
    public Profile get(UUID profileId) {
        return profiles.findById(profileId).orElseThrow();
    }

    @Transactional(readOnly = true)
    public Optional<Profile> findOwn(String username) {
        return profiles.findByUsername(username);
    }

    @Transactional(readOnly = true)
    public List<Profile> findAll(Collection<UUID> ids) {
        return profiles.findByIdIn(ids);
    }
}
