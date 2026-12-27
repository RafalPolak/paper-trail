package io.papertrail.permit.adapter.in.workflow;

import io.papertrail.api.generated.model.SupervisorSignoffContext;
import io.papertrail.api.generated.model.SupervisorSignoffSubmission;
import io.papertrail.api.generated.model.TaskContext;
import io.papertrail.identity.CurrentUser;
import io.papertrail.permit.PermitCases;
import io.papertrail.permit.PermitTaskSubjects;
import io.papertrail.permit.ProjectDataMapper;
import io.papertrail.permit.application.PermitDesk;
import io.papertrail.tasks.TaskActionHandler;
import io.papertrail.tasks.TaskSubject;
import io.papertrail.workflow.WorkItem;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** The task "Sign off approval" in {@code pt-permit-application}, for risky projects. */
@Component
class SupervisorSignoffHandler implements TaskActionHandler<SupervisorSignoffSubmission> {

    private final PermitDesk desk;
    private final PermitCases permitCases;
    private final PermitTaskSubjects subjects;

    SupervisorSignoffHandler(PermitDesk desk, PermitCases permitCases, PermitTaskSubjects subjects) {
        this.desk = desk;
        this.permitCases = permitCases;
        this.subjects = subjects;
    }

    @Override
    public String formKey() {
        return SupervisorSignoffContext.FormKeyEnum.PT_SUPERVISOR_SIGNOFF.getValue();
    }

    @Override
    public Class<SupervisorSignoffSubmission> submissionType() {
        return SupervisorSignoffSubmission.class;
    }

    @Override
    public Map<String, TaskSubject> describe(Set<String> businessKeys) {
        return subjects.of(businessKeys);
    }

    @Override
    public TaskContext context(WorkItem item) {
        var permitCase = permitCases.getSubmitted(UUID.fromString(item.businessKey()));
        var decision = permitCase.decision().orElseThrow();
        return new SupervisorSignoffContext(
                        SupervisorSignoffContext.FormKeyEnum.PT_SUPERVISOR_SIGNOFF,
                        permitCase.id(),
                        permitCase.applicant().name(),
                        ProjectDataMapper.toApi(permitCase.project()),
                        decision.decidedBy())
                .reason(decision.reason());
    }

    @Override
    public Map<String, Object> complete(WorkItem item, SupervisorSignoffSubmission submission, CurrentUser user) {
        desk.sign(
                UUID.fromString(item.businessKey()),
                submission.getApproved(),
                submission.getReason(),
                user.username());
        return Map.of("approved", submission.getApproved());
    }
}
