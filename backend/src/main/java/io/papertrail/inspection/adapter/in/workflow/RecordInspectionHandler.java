package io.papertrail.inspection.adapter.in.workflow;

import io.papertrail.api.generated.model.RecordInspectionContext;
import io.papertrail.api.generated.model.RecordInspectionSubmission;
import io.papertrail.api.generated.model.TaskContext;
import io.papertrail.identity.CurrentUser;
import io.papertrail.inspection.adapter.in.VisitMapper;
import io.papertrail.inspection.application.InspectionDesk;
import io.papertrail.inspection.domain.Outcome;
import io.papertrail.inspection.domain.Visit;
import io.papertrail.permit.PermitCases;
import io.papertrail.permit.PermitTaskSubjects;
import io.papertrail.permit.ProjectDataMapper;
import io.papertrail.tasks.TaskActionHandler;
import io.papertrail.tasks.TaskSubject;
import io.papertrail.workflow.WorkItem;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** The task "Record findings" in {@code pt-site-inspection}. It belongs to the inspector who scheduled the visit. */
@Component
class RecordInspectionHandler implements TaskActionHandler<RecordInspectionSubmission> {

    private final InspectionDesk desk;
    private final PermitCases permitCases;
    private final PermitTaskSubjects subjects;

    RecordInspectionHandler(InspectionDesk desk, PermitCases permitCases, PermitTaskSubjects subjects) {
        this.desk = desk;
        this.permitCases = permitCases;
        this.subjects = subjects;
    }

    @Override
    public String formKey() {
        return RecordInspectionContext.FormKeyEnum.PT_RECORD_INSPECTION.getValue();
    }

    @Override
    public Class<RecordInspectionSubmission> submissionType() {
        return RecordInspectionSubmission.class;
    }

    @Override
    public Map<String, TaskSubject> describe(Set<String> businessKeys) {
        return subjects.of(businessKeys);
    }

    @Override
    public TaskContext context(WorkItem item) {
        var applicationId = UUID.fromString(item.businessKey());
        var permitCase = permitCases.findCase(applicationId).orElseThrow();
        List<Visit> visits = desk.findAll(applicationId);
        return new RecordInspectionContext(
                RecordInspectionContext.FormKeyEnum.PT_RECORD_INSPECTION,
                permitCase.applicant().name(),
                ProjectDataMapper.toApi(permitCase.project()),
                visits.getLast().visitAt().atOffset(ZoneOffset.UTC),
                VisitMapper.toApi(visits.subList(0, visits.size() - 1)));
    }

    @Override
    public Map<String, Object> complete(WorkItem item, RecordInspectionSubmission submission, CurrentUser user) {
        desk.record(
                UUID.fromString(item.businessKey()),
                Outcome.valueOf(submission.getOutcome().name()),
                submission.getReport(),
                submission.getStructuralConcern(),
                submission.getSafetyHazard());
        return Map.of(
                "outcome", submission.getOutcome().name(),
                "structuralConcern", submission.getStructuralConcern(),
                "safetyHazard", submission.getSafetyHazard());
    }
}
