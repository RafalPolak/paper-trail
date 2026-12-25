package io.papertrail.documents.adapter.in.workflow;

import io.papertrail.api.generated.model.PermitDocumentType;
import io.papertrail.api.generated.model.TaskContext;
import io.papertrail.api.generated.model.VerifyDocumentsContext;
import io.papertrail.api.generated.model.VerifyDocumentsSubmission;
import io.papertrail.documents.adapter.in.DocumentMapper;
import io.papertrail.documents.application.DocumentDesk;
import io.papertrail.documents.domain.DocumentCheck;
import io.papertrail.documents.domain.DocumentCheck.Outcome;
import io.papertrail.identity.CurrentUser;
import io.papertrail.permit.PermitCase;
import io.papertrail.permit.PermitCases;
import io.papertrail.permit.ProjectDataMapper;
import io.papertrail.tasks.TaskActionHandler;
import io.papertrail.tasks.TaskSubject;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
class VerifyDocumentsHandler implements TaskActionHandler<VerifyDocumentsSubmission> {

    private final DocumentDesk desk;
    private final PermitCases permitCases;

    VerifyDocumentsHandler(DocumentDesk desk, PermitCases permitCases) {
        this.desk = desk;
        this.permitCases = permitCases;
    }

    @Override
    public String formKey() {
        return VerifyDocumentsContext.FormKeyEnum.PT_VERIFY_DOCUMENTS.getValue();
    }

    @Override
    public Class<VerifyDocumentsSubmission> submissionType() {
        return VerifyDocumentsSubmission.class;
    }

    @Override
    public Map<String, TaskSubject> describe(Set<String> businessKeys) {
        return permitCases.findCases(businessKeys.stream().map(UUID::fromString).toList()).stream()
                .collect(Collectors.toMap(
                        found -> found.id().toString(),
                        found -> new TaskSubject(found.reference(), found.project().siteAddress())));
    }

    @Override
    public TaskContext context(String businessKey) {
        var applicationId = UUID.fromString(businessKey);
        var folder = desk.open(applicationId);
        PermitCase permitCase = folder.permitCase();
        return new VerifyDocumentsContext(
                        VerifyDocumentsContext.FormKeyEnum.PT_VERIFY_DOCUMENTS,
                        applicationId,
                        permitCase.applicant().name(),
                        ProjectDataMapper.toApi(permitCase.project()),
                        DocumentMapper.toApi(folder),
                        desk.isTryLeft(applicationId))
                .previousNote(folder.check().flatMap(DocumentCheck::note).orElse(null));
    }

    @Override
    public Map<String, Object> complete(String businessKey, VerifyDocumentsSubmission submission, CurrentUser user) {
        Set<PermitDocumentType> problems = submission.getProblems();
        var outcome = desk.decide(
                UUID.fromString(businessKey),
                problems.stream().map(DocumentMapper::toDomain).collect(Collectors.toSet()),
                submission.getNote(),
                user.username());
        return Map.of("documentsComplete", outcome == Outcome.COMPLETE, "tryLeft", outcome == Outcome.ASK_AGAIN);
    }
}
