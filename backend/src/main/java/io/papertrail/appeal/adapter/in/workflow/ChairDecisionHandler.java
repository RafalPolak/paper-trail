package io.papertrail.appeal.adapter.in.workflow;

import io.papertrail.api.generated.model.ChairDecisionContext;
import io.papertrail.api.generated.model.ChairDecisionSubmission;
import io.papertrail.api.generated.model.TaskContext;
import io.papertrail.appeal.adapter.in.AppealMapper;
import io.papertrail.appeal.application.AppealDesk;
import io.papertrail.identity.CurrentUser;
import io.papertrail.permit.Decision;
import io.papertrail.permit.PermitCase;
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

/** The task "Decide as chair" in {@code pt-appeal}, for appeals whose panel took too long. */
@Component
class ChairDecisionHandler implements TaskActionHandler<ChairDecisionSubmission> {

    private final AppealDesk desk;
    private final PermitCases permitCases;
    private final PermitTaskSubjects subjects;

    ChairDecisionHandler(AppealDesk desk, PermitCases permitCases, PermitTaskSubjects subjects) {
        this.desk = desk;
        this.permitCases = permitCases;
        this.subjects = subjects;
    }

    @Override
    public String formKey() {
        return ChairDecisionContext.FormKeyEnum.PT_CHAIR_DECISION.getValue();
    }

    @Override
    public Class<ChairDecisionSubmission> submissionType() {
        return ChairDecisionSubmission.class;
    }

    @Override
    public Map<String, TaskSubject> describe(Set<String> businessKeys) {
        return subjects.of(businessKeys);
    }

    @Override
    public TaskContext context(WorkItem item) {
        var permitCase = permitCases.getSubmitted(UUID.fromString(item.businessKey()));
        var appeal = desk.get(permitCase.id());
        return new ChairDecisionContext(
                ChairDecisionContext.FormKeyEnum.PT_CHAIR_DECISION,
                permitCase.id(),
                permitCase.applicant().name(),
                ProjectDataMapper.toApi(permitCase.project()),
                appeal.grounds(),
                reasonOf(permitCase),
                AppealMapper.votes(appeal));
    }

    @Override
    public Map<String, Object> complete(WorkItem item, ChairDecisionSubmission submission, CurrentUser user) {
        desk.decideAsChair(UUID.fromString(item.businessKey()), submission.getReason(), user.username());
        return Map.of(
                "appealOutcome",
                AppealMapper.toDomain(submission.getVote()).outcome().name());
    }

    private static String reasonOf(PermitCase permitCase) {
        return permitCase.decision().map(Decision::reason).orElseThrow();
    }
}
