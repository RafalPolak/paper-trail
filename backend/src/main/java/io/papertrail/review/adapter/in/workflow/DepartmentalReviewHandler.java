package io.papertrail.review.adapter.in.workflow;

import io.papertrail.api.generated.model.DepartmentalReviewContext;
import io.papertrail.api.generated.model.DepartmentalReviewSubmission;
import io.papertrail.api.generated.model.TaskContext;
import io.papertrail.identity.CurrentUser;
import io.papertrail.permit.PermitCases;
import io.papertrail.permit.PermitTaskSubjects;
import io.papertrail.permit.ProjectDataMapper;
import io.papertrail.review.application.ReviewDesk;
import io.papertrail.review.domain.Department;
import io.papertrail.review.domain.Recommendation;
import io.papertrail.tasks.TaskActionHandler;
import io.papertrail.tasks.TaskSubject;
import io.papertrail.workflow.WorkItem;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** The task "Departmental review" in {@code pt-permit-application}. Every department that has a say gets one. */
@Component
class DepartmentalReviewHandler implements TaskActionHandler<DepartmentalReviewSubmission> {

    private final ReviewDesk desk;
    private final PermitCases permitCases;
    private final PermitTaskSubjects subjects;

    DepartmentalReviewHandler(ReviewDesk desk, PermitCases permitCases, PermitTaskSubjects subjects) {
        this.desk = desk;
        this.permitCases = permitCases;
        this.subjects = subjects;
    }

    @Override
    public String formKey() {
        return DepartmentalReviewContext.FormKeyEnum.PT_DEPARTMENTAL_REVIEW.getValue();
    }

    @Override
    public Class<DepartmentalReviewSubmission> submissionType() {
        return DepartmentalReviewSubmission.class;
    }

    @Override
    public Map<String, TaskSubject> describe(Set<String> businessKeys) {
        return subjects.of(businessKeys);
    }

    @Override
    public TaskContext context(WorkItem item) {
        var permitCase = permitCases.getSubmitted(UUID.fromString(item.businessKey()));
        return new DepartmentalReviewContext(
                DepartmentalReviewContext.FormKeyEnum.PT_DEPARTMENTAL_REVIEW,
                permitCase.id(),
                permitCase.applicant().name(),
                ProjectDataMapper.toApi(permitCase.project()),
                io.papertrail.api.generated.model.Department.valueOf(departmentOf(item).name()));
    }

    @Override
    public Map<String, Object> complete(WorkItem item, DepartmentalReviewSubmission submission, CurrentUser user) {
        desk.review(
                UUID.fromString(item.businessKey()),
                departmentOf(item),
                Recommendation.valueOf(submission.getRecommendation().name()),
                submission.getComments(),
                user.username());
        return Map.of();
    }

    /** The process starts this step once per department. */
    private static Department departmentOf(WorkItem item) {
        return Department.of(item.topic().orElseThrow());
    }
}
