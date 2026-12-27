package io.papertrail.inspection.adapter.in.workflow;

import io.papertrail.api.generated.model.ReassignInspectionContext;
import io.papertrail.api.generated.model.ReassignInspectionSubmission;
import io.papertrail.api.generated.model.TaskContext;
import io.papertrail.identity.CurrentUser;
import io.papertrail.inspection.application.InspectionDesk;
import io.papertrail.permit.PermitCases;
import io.papertrail.permit.PermitTaskSubjects;
import io.papertrail.permit.ProjectDataMapper;
import io.papertrail.tasks.TaskActionHandler;
import io.papertrail.tasks.TaskSubject;
import io.papertrail.workflow.WorkItem;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** The task "Reassign inspection" in {@code pt-site-inspection}, for visits that nobody scheduled in time. */
@Component
class ReassignInspectionHandler implements TaskActionHandler<ReassignInspectionSubmission> {

    private final InspectionDesk desk;
    private final PermitCases permitCases;
    private final PermitTaskSubjects subjects;

    ReassignInspectionHandler(InspectionDesk desk, PermitCases permitCases, PermitTaskSubjects subjects) {
        this.desk = desk;
        this.permitCases = permitCases;
        this.subjects = subjects;
    }

    @Override
    public String formKey() {
        return ReassignInspectionContext.FormKeyEnum.PT_REASSIGN_INSPECTION.getValue();
    }

    @Override
    public Class<ReassignInspectionSubmission> submissionType() {
        return ReassignInspectionSubmission.class;
    }

    @Override
    public Map<String, TaskSubject> describe(Set<String> businessKeys) {
        return subjects.of(businessKeys);
    }

    @Override
    public TaskContext context(WorkItem item) {
        var applicationId = UUID.fromString(item.businessKey());
        var permitCase = permitCases.findCase(applicationId).orElseThrow();
        return new ReassignInspectionContext(
                ReassignInspectionContext.FormKeyEnum.PT_REASSIGN_INSPECTION,
                permitCase.applicant().name(),
                ProjectDataMapper.toApi(permitCase.project()));
    }

    @Override
    public Map<String, Object> complete(WorkItem item, ReassignInspectionSubmission submission, CurrentUser user) {
        desk.reassign(UUID.fromString(item.businessKey()), user.username());
        // The teams have the same names as in inspector-assignment.dmn.
        return Map.of("inspectorGroup", "inspectors-" + submission.getTeam().name().toLowerCase(Locale.ROOT));
    }
}
