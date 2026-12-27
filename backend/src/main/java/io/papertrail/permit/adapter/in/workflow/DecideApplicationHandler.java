package io.papertrail.permit.adapter.in.workflow;

import io.papertrail.api.generated.model.DecideApplicationContext;
import io.papertrail.api.generated.model.DecideApplicationSubmission;
import io.papertrail.api.generated.model.RiskLevel;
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

/**
 * The task "Decide application" in {@code pt-permit-application}. It appears once more if an appeal sends the
 * case back.
 */
@Component
class DecideApplicationHandler implements TaskActionHandler<DecideApplicationSubmission> {

    private final PermitDesk desk;
    private final PermitCases permitCases;
    private final PermitTaskSubjects subjects;

    DecideApplicationHandler(PermitDesk desk, PermitCases permitCases, PermitTaskSubjects subjects) {
        this.desk = desk;
        this.permitCases = permitCases;
        this.subjects = subjects;
    }

    @Override
    public String formKey() {
        return DecideApplicationContext.FormKeyEnum.PT_DECIDE_APPLICATION.getValue();
    }

    @Override
    public Class<DecideApplicationSubmission> submissionType() {
        return DecideApplicationSubmission.class;
    }

    @Override
    public Map<String, TaskSubject> describe(Set<String> businessKeys) {
        return subjects.of(businessKeys);
    }

    @Override
    public TaskContext context(WorkItem item) {
        var permitCase = permitCases.getSubmitted(UUID.fromString(item.businessKey()));
        var riskLevel = permitCase.terms().orElseThrow().riskLevel();
        return new DecideApplicationContext(
                        DecideApplicationContext.FormKeyEnum.PT_DECIDE_APPLICATION,
                        permitCase.id(),
                        permitCase.applicant().name(),
                        ProjectDataMapper.toApi(permitCase.project()),
                        riskLevel.needsSecondSignature())
                .riskLevel(RiskLevel.valueOf(riskLevel.name()));
    }

    @Override
    public Map<String, Object> complete(WorkItem item, DecideApplicationSubmission submission, CurrentUser user) {
        var needsSignature = desk.decide(
                UUID.fromString(item.businessKey()),
                submission.getApproved(),
                submission.getReason(),
                user.username());
        return Map.of("approved", submission.getApproved(), "needsSignature", needsSignature);
    }
}
