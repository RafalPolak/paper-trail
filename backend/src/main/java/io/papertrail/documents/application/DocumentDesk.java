package io.papertrail.documents.application;

import static io.papertrail.workflow.ProcessMessage.DOCUMENTS_RESUBMITTED;

import io.papertrail.documents.domain.Document;
import io.papertrail.documents.domain.DocumentCheck.Outcome;
import io.papertrail.documents.domain.DocumentCheck;
import io.papertrail.documents.domain.DocumentChecks;
import io.papertrail.documents.domain.DocumentStorage;
import io.papertrail.documents.domain.DocumentType;
import io.papertrail.documents.domain.Documents;
import io.papertrail.documents.domain.FileSignature;
import io.papertrail.documents.domain.Folder.Slot;
import io.papertrail.documents.domain.Folder;
import io.papertrail.identity.CurrentUser;
import io.papertrail.notification.Notifications.Email;
import io.papertrail.notification.Notifications;
import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.PermitCase;
import io.papertrail.permit.PermitCases;
import io.papertrail.shared.ProblemException;
import io.papertrail.shared.RetryOnConflict;
import io.papertrail.timeline.Timeline;
import io.papertrail.workflow.Processes;
import java.io.InputStream;
import java.time.Clock;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Everything people and the process do with the documents of an application. */
@Service
@Transactional
@EnableConfigurationProperties(DocumentProperties.class)
public class DocumentDesk {

    private static final Logger LOG = LoggerFactory.getLogger(DocumentDesk.class);

    public record Download(String filename, long size, InputStream content) {}

    private final PermitCases permitCases;
    private final Documents documents;
    private final DocumentChecks checks;
    private final DocumentStorage storage;
    private final Processes processes;
    private final Notifications notifications;
    private final Timeline timeline;
    private final DocumentProperties properties;
    private final Clock clock;

    DocumentDesk(
            PermitCases permitCases,
            Documents documents,
            DocumentChecks checks,
            DocumentStorage storage,
            Processes processes,
            Notifications notifications,
            Timeline timeline,
            DocumentProperties properties,
            Clock clock) {
        this.permitCases = permitCases;
        this.documents = documents;
        this.checks = checks;
        this.storage = storage;
        this.processes = processes;
        this.notifications = notifications;
        this.timeline = timeline;
        this.properties = properties;
        this.clock = clock;
    }

    // ---- Applicants

    /** Adds a document, or replaces the one from the same round. Files of earlier rounds stay as they were. */
    @RetryOnConflict
    public void upload(UUID applicationId, DocumentType type, String filename, byte[] content, CurrentUser user) {
        var folder = openOwn(applicationId, user);
        if (!folder.required().contains(type)) {
            throw ProblemException.invalid("DOCUMENT_NOT_NEEDED", "This application doesn't need that document.");
        }
        if (!folder.isUploadable(type)) {
            throw ProblemException.conflict("UPLOAD_CLOSED", "You can't change this document right now.");
        }
        if (!FileSignature.isAccepted(content)) {
            throw ProblemException.invalid(
                    "FILE_TYPE_NOT_SUPPORTED", "We can only read PDF, JPEG and PNG files. Please convert your file first.");
        }
        var document = folder.current(type)
                .filter(existing -> existing.round() == folder.round())
                .orElseGet(() -> new Document(applicationId, type, folder.round()));
        if (document.storageKey() != null) {
            storage.delete(document.storageKey());
        }
        document.setContent(filename, content.length, storage.store(content), clock.instant());
        documents.save(document);
        LOG.info("Case {}: stored {} for round {}, {} bytes", applicationId, type, folder.round(), content.length);
    }

    /** The applicant says that everything we asked for is there. A clerk then looks at it again. */
    @RetryOnConflict
    public void resubmit(UUID applicationId, CurrentUser user) {
        var folder = openOwn(applicationId, user);
        if (folder.permitCase().status() != ApplicationStatus.AWAITING_DOCUMENTS) {
            throw ProblemException.conflict("NOTHING_REQUESTED", "We aren't waiting for documents right now.");
        }
        if (folder.slots().stream().anyMatch(Slot::needed)) {
            throw ProblemException.conflict("DOCUMENTS_STILL_MISSING", "Upload all the documents we asked for first.");
        }
        timeline.record(applicationId.toString(), "DOCUMENTS_RESUBMITTED", user.username());
        processes.deliver(DOCUMENTS_RESUBMITTED, applicationId.toString(), user.username());
    }

    // ---- Applicants and case staff

    /** Staff can't open the documents of a draft. It is nobody's business but the applicant's. */
    @Transactional(readOnly = true)
    public Folder open(UUID applicationId, CurrentUser user) {
        return open(permitCases.getVisible(applicationId, user).id());
    }

    @Transactional(readOnly = true)
    public Download download(UUID applicationId, DocumentType type, CurrentUser user) {
        var document = open(applicationId, user).current(type).orElseThrow(DocumentDesk::notFound);
        return new Download(document.filename(), document.size(), storage.open(document.storageKey()));
    }

    // ---- Clerks

    /** @param problems documents that have to be sent again */
    public Outcome decide(UUID applicationId, Set<DocumentType> problems, String note, String clerk) {
        if (!open(applicationId).required().containsAll(problems)) {
            throw ProblemException.invalid("DOCUMENT_NOT_NEEDED", "This application doesn't need all of these documents.");
        }
        return check(applicationId).decide(problems, note, properties.maxResubmissions(), clerk, clock.instant());
    }

    @Transactional(readOnly = true)
    public boolean isTryLeft(UUID applicationId) {
        return check(applicationId).isTryLeft(properties.maxResubmissions());
    }

    // ---- The process

    /** Finds out what was never sent, so that no clerk can overlook it. */
    public void screen(UUID applicationId) {
        var folder = open(applicationId);
        var check = folder.check().orElseGet(() -> checks.save(new DocumentCheck(applicationId)));
        check.screen(folder.missing());
    }

    /** In the background. Does nothing if the applicant was faster than this email. */
    public void sendRequest(UUID applicationId) {
        var folder = open(applicationId);
        if (folder.permitCase().status() != ApplicationStatus.AWAITING_DOCUMENTS) {
            LOG.info("Case {}: no request for documents, they are already here", applicationId);
            return;
        }
        var applicant = folder.permitCase().applicant();
        notifications.send(new Email(
                "documents-requested:%s:%d".formatted(applicationId, folder.round()),
                applicant.email(),
                "We need documents for your application " + folder.permitCase().reference(),
                """
                Hello %s,

                we checked your application for %s and need something from you:

                %s

                Sign in and open the application to see which documents to upload.

                Paper Trail permit office
                """.formatted(
                        applicant.name(),
                        folder.permitCase().project().siteAddress(),
                        check(applicationId).note().orElseThrow())));
    }

    /** In the background. Does nothing if a clerk was faster than this email. */
    public void remindClerks(UUID applicationId) {
        var folder = open(applicationId);
        if (folder.permitCase().status() != ApplicationStatus.IN_DOCUMENT_CHECK) {
            LOG.info("Case {}: no reminder for the clerks, the documents are already checked", applicationId);
            return;
        }
        var reference = folder.permitCase().reference();
        notifications.send(new Email(
                "document-check-overdue:%s:%d".formatted(applicationId, folder.round()),
                notifications.mailboxOf("clerks"),
                "Overdue: documents of " + reference,
                "The documents of application %s are still waiting to be checked. You find them in the inbox."
                        .formatted(reference)));
    }

    // ----

    /** For the process and for tasks, which have already checked who is asking. */
    @Transactional(readOnly = true)
    public Folder open(UUID applicationId) {
        PermitCase permitCase = permitCases.findCase(applicationId).orElseThrow(DocumentDesk::notFound);
        return new Folder(permitCase, documents.findByApplicationId(applicationId), checks.findById(applicationId));
    }

    private Folder openOwn(UUID applicationId, CurrentUser user) {
        var folder = open(applicationId);
        if (!folder.permitCase().belongsTo(user.username())) {
            throw notFound();
        }
        return folder;
    }

    private DocumentCheck check(UUID applicationId) {
        return checks.findById(applicationId).orElseThrow();
    }

    private static ProblemException notFound() {
        return ProblemException.notFound("DOCUMENT_NOT_FOUND", "We couldn't find what you are looking for.");
    }
}
