package io.papertrail.inspection.adapter.in.workflow;

import io.papertrail.api.generated.model.StructuralReviewContext;
import io.papertrail.api.generated.model.StructuralReviewSubmission;
import io.papertrail.api.generated.model.TaskContext;
import io.papertrail.identity.CurrentUser;
import io.papertrail.inspection.application.InspectionDesk;
import io.papertrail.permit.PermitCases;
import io.papertrail.permit.PermitTaskSubjects;
import io.papertrail.permit.ProjectDataMapper;
import io.papertrail.tasks.TaskActionHandler;
import io.papertrail.tasks.TaskSubject;
import io.papertrail.workflow.WorkItem;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** The task "Review structure" in {@code pt-site-inspection}, if the inspector has doubts about the structure. */
@Component
class StructuralReviewHandler implements TaskActionHandler<StructuralReviewSubmission> {

    private final InspectionDesk desk;
    private final PermitCases permitCases;
    private final PermitTaskSubjects subjects;

    StructuralReviewHandler(InspectionDesk desk, PermitCases permitCases, PermitTaskSubjects subjects) {
        this.desk = desk;
        this.permitCases = permitCases;
        this.subjects = subjects;
    }

    @Override
    public String formKey() {
        return StructuralReviewContext.FormKeyEnum.PT_STRUCTURAL_REVIEW.getValue();
    }

    @Override
    public Class<StructuralReviewSubmission> submissionType() {
        return StructuralReviewSubmission.class;
    }

    @Override
    public Map<String, TaskSubject> describe(Set<String> businessKeys) {
        return subjects.of(businessKeys);
    }

    @Override
    public TaskContext context(WorkItem item) {
        var applicationId = UUID.fromString(item.businessKey());
        var permitCase = permitCases.findCase(applicationId).orElseThrow();
        var visit = desk.latest(applicationId);
        return new StructuralReviewContext(
                StructuralReviewContext.FormKeyEnum.PT_STRUCTURAL_REVIEW,
                permitCase.applicant().name(),
                ProjectDataMapper.toApi(permitCase.project()),
                visit.visitAt().atOffset(ZoneOffset.UTC),
                visit.report().orElseThrow());
    }

    @Override
    public Map<String, Object> complete(WorkItem item, StructuralReviewSubmission submission, CurrentUser user) {
        var outcome = desk.review(
                UUID.fromString(item.businessKey()), submission.getSafe(), submission.getAssessment(), user.username());
        return Map.of("outcome", outcome.name());
    }
}
