package io.papertrail.cases.adapter.in.workflow;

import io.papertrail.api.generated.model.AssessMoratoriumContext;
import io.papertrail.api.generated.model.AssessMoratoriumSubmission;
import io.papertrail.api.generated.model.TaskContext;
import io.papertrail.cases.application.CaseDesk;
import io.papertrail.identity.CurrentUser;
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

/** The task "Assess moratorium" in {@code pt-permit-application}. The case itself goes on in the meantime. */
@Component
class AssessMoratoriumHandler implements TaskActionHandler<AssessMoratoriumSubmission> {

    private final CaseDesk desk;
    private final PermitCases permitCases;
    private final PermitTaskSubjects subjects;

    AssessMoratoriumHandler(CaseDesk desk, PermitCases permitCases, PermitTaskSubjects subjects) {
        this.desk = desk;
        this.permitCases = permitCases;
        this.subjects = subjects;
    }

    @Override
    public String formKey() {
        return AssessMoratoriumContext.FormKeyEnum.PT_ASSESS_MORATORIUM.getValue();
    }

    @Override
    public Class<AssessMoratoriumSubmission> submissionType() {
        return AssessMoratoriumSubmission.class;
    }

    @Override
    public Map<String, TaskSubject> describe(Set<String> businessKeys) {
        return subjects.of(businessKeys);
    }

    @Override
    public TaskContext context(WorkItem item) {
        var permitCase = permitCases.getSubmitted(UUID.fromString(item.businessKey()));
        var moratorium = desk.moratorium(UUID.fromString(item.topic().orElseThrow()));
        return new AssessMoratoriumContext(
                AssessMoratoriumContext.FormKeyEnum.PT_ASSESS_MORATORIUM,
                permitCase.id(),
                permitCase.applicant().name(),
                ProjectDataMapper.toApi(permitCase.project()),
                moratorium.reason(),
                moratorium.declaredAt().atOffset(ZoneOffset.UTC));
    }

    @Override
    public Map<String, Object> complete(WorkItem item, AssessMoratoriumSubmission submission, CurrentUser user) {
        desk.assessMoratorium(
                UUID.fromString(item.businessKey()),
                submission.getAffected(),
                submission.getNote(),
                user.username());
        return Map.of();
    }
}
