package io.papertrail.cases.adapter.in.workflow;

import io.papertrail.api.generated.model.ReviewOverdueCaseContext;
import io.papertrail.api.generated.model.ReviewOverdueCaseSubmission;
import io.papertrail.api.generated.model.TaskContext;
import io.papertrail.cases.application.CaseDesk;
import io.papertrail.identity.CurrentUser;
import io.papertrail.permit.PermitCaseMapper;
import io.papertrail.permit.PermitCases;
import io.papertrail.permit.PermitTaskSubjects;
import io.papertrail.permit.ProjectDataMapper;
import io.papertrail.tasks.TaskActionHandler;
import io.papertrail.tasks.TaskSubject;
import io.papertrail.workflow.WorkItem;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** The task "Review overdue case" in {@code pt-permit-application}. The case itself goes on in the meantime. */
@Component
class ReviewOverdueCaseHandler implements TaskActionHandler<ReviewOverdueCaseSubmission> {

    private final CaseDesk desk;
    private final PermitCases permitCases;
    private final PermitTaskSubjects subjects;

    ReviewOverdueCaseHandler(CaseDesk desk, PermitCases permitCases, PermitTaskSubjects subjects) {
        this.desk = desk;
        this.permitCases = permitCases;
        this.subjects = subjects;
    }

    @Override
    public String formKey() {
        return ReviewOverdueCaseContext.FormKeyEnum.PT_REVIEW_OVERDUE_CASE.getValue();
    }

    @Override
    public Class<ReviewOverdueCaseSubmission> submissionType() {
        return ReviewOverdueCaseSubmission.class;
    }

    @Override
    public Map<String, TaskSubject> describe(Set<String> businessKeys) {
        return subjects.of(businessKeys);
    }

    @Override
    public TaskContext context(WorkItem item) {
        var permitCase = permitCases.getSubmitted(UUID.fromString(item.businessKey()));
        var application = PermitCaseMapper.toApi(permitCase);
        return new ReviewOverdueCaseContext(
                ReviewOverdueCaseContext.FormKeyEnum.PT_REVIEW_OVERDUE_CASE,
                permitCase.id(),
                permitCase.applicant().name(),
                ProjectDataMapper.toApi(permitCase.project()),
                application.getStatus(),
                application.getCreatedAt());
    }

    @Override
    public Map<String, Object> complete(WorkItem item, ReviewOverdueCaseSubmission submission, CurrentUser user) {
        desk.reviewOverdueCase(UUID.fromString(item.businessKey()), submission.getNote(), user.username());
        return Map.of();
    }
}
