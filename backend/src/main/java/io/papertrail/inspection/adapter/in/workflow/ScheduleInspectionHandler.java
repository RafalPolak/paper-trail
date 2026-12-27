package io.papertrail.inspection.adapter.in.workflow;

import io.papertrail.api.generated.model.ScheduleInspectionContext;
import io.papertrail.api.generated.model.ScheduleInspectionSubmission;
import io.papertrail.api.generated.model.TaskContext;
import io.papertrail.identity.CurrentUser;
import io.papertrail.inspection.adapter.in.VisitMapper;
import io.papertrail.inspection.application.InspectionDesk;
import io.papertrail.permit.PermitCases;
import io.papertrail.permit.PermitTaskSubjects;
import io.papertrail.permit.ProjectDataMapper;
import io.papertrail.tasks.TaskActionHandler;
import io.papertrail.tasks.TaskSubject;
import io.papertrail.workflow.WorkItem;
import java.util.Date;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** The task "Schedule visit" in {@code pt-site-inspection}. Whoever does it also makes the visit. */
@Component
class ScheduleInspectionHandler implements TaskActionHandler<ScheduleInspectionSubmission> {

    private final InspectionDesk desk;
    private final PermitCases permitCases;
    private final PermitTaskSubjects subjects;

    ScheduleInspectionHandler(InspectionDesk desk, PermitCases permitCases, PermitTaskSubjects subjects) {
        this.desk = desk;
        this.permitCases = permitCases;
        this.subjects = subjects;
    }

    @Override
    public String formKey() {
        return ScheduleInspectionContext.FormKeyEnum.PT_SCHEDULE_INSPECTION.getValue();
    }

    @Override
    public Class<ScheduleInspectionSubmission> submissionType() {
        return ScheduleInspectionSubmission.class;
    }

    @Override
    public Map<String, TaskSubject> describe(Set<String> businessKeys) {
        return subjects.of(businessKeys);
    }

    @Override
    public TaskContext context(WorkItem item) {
        var applicationId = UUID.fromString(item.businessKey());
        var permitCase = permitCases.findCase(applicationId).orElseThrow();
        return new ScheduleInspectionContext(
                ScheduleInspectionContext.FormKeyEnum.PT_SCHEDULE_INSPECTION,
                permitCase.applicant().name(),
                ProjectDataMapper.toApi(permitCase.project()),
                VisitMapper.toApi(desk.findAll(applicationId)));
    }

    @Override
    public Map<String, Object> complete(WorkItem item, ScheduleInspectionSubmission submission, CurrentUser user) {
        var visitAt = submission.getVisitAt().toInstant();
        desk.schedule(UUID.fromString(item.businessKey()), visitAt, user.username());
        return Map.of("visitAt", Date.from(visitAt), "inspector", user.username());
    }
}
