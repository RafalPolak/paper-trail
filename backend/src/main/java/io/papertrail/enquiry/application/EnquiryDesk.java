package io.papertrail.enquiry.application;

import io.papertrail.enquiry.domain.Applicant;
import io.papertrail.enquiry.domain.Enquiries;
import io.papertrail.enquiry.domain.Enquiry;
import io.papertrail.notification.Notifications;
import io.papertrail.notification.Notifications.Email;
import io.papertrail.shared.ProblemException;
import io.papertrail.timeline.Timeline;
import io.papertrail.workflow.Processes;
import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Everything people and the process do with enquiries. */
@Service
@Transactional
public class EnquiryDesk {

    static final String PROCESS = "pt-enquiry";

    private final Enquiries enquiries;
    private final Processes processes;
    private final Notifications notifications;
    private final Timeline timeline;
    private final Clock clock;

    EnquiryDesk(
            Enquiries enquiries,
            Processes processes,
            Notifications notifications,
            Timeline timeline,
            Clock clock) {
        this.enquiries = enquiries;
        this.processes = processes;
        this.notifications = notifications;
        this.timeline = timeline;
        this.clock = clock;
    }

    /** Stores the enquiry and starts its process. Both happen, or neither. */
    public Enquiry submit(Applicant applicant, String subject, String question) {
        var enquiry = enquiries.save(
                Enquiry.submit(enquiries.nextNumber(), applicant, subject, question, clock.instant()));
        timeline.record(enquiry.id().toString(), "ENQUIRY_SUBMITTED", applicant.username());
        processes.start(PROCESS, enquiry.id().toString(), applicant.username());
        return enquiry;
    }

    /** Only saves the answer. The process sends it in the background, see {@link #sendAnswer}. */
    public void answer(UUID enquiryId, String answer, String clerk) {
        get(enquiryId).answer(answer, clerk, clock.instant());
        timeline.record(enquiryId.toString(), "ENQUIRY_ANSWERED", clerk);
    }

    /** Called by the process, in the background. */
    public void sendAnswer(UUID enquiryId) {
        var enquiry = get(enquiryId);
        notifications.send(new Email(
                "enquiry-answer:" + enquiryId,
                enquiry.applicant().email(),
                "Answer to your enquiry " + enquiry.reference(),
                """
                Hello %s,

                you asked: %s

                %s

                Paper Trail permit office
                """.formatted(enquiry.applicant().name(), enquiry.subject(), enquiry.answer().orElseThrow())));
        timeline.record(enquiryId.toString(), "ANSWER_SENT", Timeline.SYSTEM);
    }

    @Transactional(readOnly = true)
    public Enquiry get(UUID enquiryId) {
        return enquiries.findById(enquiryId).orElseThrow(EnquiryDesk::notFound);
    }

    /** Someone else's enquiry looks the same as one that doesn't exist. */
    @Transactional(readOnly = true)
    public Enquiry getOwn(UUID enquiryId, String username) {
        return enquiries.findById(enquiryId)
                .filter(enquiry -> enquiry.belongsTo(username))
                .orElseThrow(EnquiryDesk::notFound);
    }

    @Transactional(readOnly = true)
    public List<Enquiry> findOwn(String username) {
        return enquiries.findByApplicant(username);
    }

    @Transactional(readOnly = true)
    public List<Enquiry> findAll(Collection<UUID> ids) {
        return enquiries.findByIdIn(ids);
    }

    private static ProblemException notFound() {
        return ProblemException.notFound("ENQUIRY_NOT_FOUND", "We couldn't find this enquiry.");
    }
}
