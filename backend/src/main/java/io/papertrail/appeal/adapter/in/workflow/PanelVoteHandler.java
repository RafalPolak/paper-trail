package io.papertrail.appeal.adapter.in.workflow;

import io.papertrail.api.generated.model.PanelVoteContext;
import io.papertrail.api.generated.model.PanelVoteSubmission;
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

/** The task "Cast vote" in {@code pt-appeal}. Every member of the panel has one of their own. */
@Component
class PanelVoteHandler implements TaskActionHandler<PanelVoteSubmission> {

    private final AppealDesk desk;
    private final PermitCases permitCases;
    private final PermitTaskSubjects subjects;

    PanelVoteHandler(AppealDesk desk, PermitCases permitCases, PermitTaskSubjects subjects) {
        this.desk = desk;
        this.permitCases = permitCases;
        this.subjects = subjects;
    }

    @Override
    public String formKey() {
        return PanelVoteContext.FormKeyEnum.PT_PANEL_VOTE.getValue();
    }

    @Override
    public Class<PanelVoteSubmission> submissionType() {
        return PanelVoteSubmission.class;
    }

    @Override
    public Map<String, TaskSubject> describe(Set<String> businessKeys) {
        return subjects.of(businessKeys);
    }

    @Override
    public TaskContext context(WorkItem item) {
        var permitCase = permitCases.getSubmitted(UUID.fromString(item.businessKey()));
        var appeal = desk.get(permitCase.id());
        return new PanelVoteContext(
                PanelVoteContext.FormKeyEnum.PT_PANEL_VOTE,
                permitCase.id(),
                permitCase.applicant().name(),
                ProjectDataMapper.toApi(permitCase.project()),
                appeal.grounds(),
                reasonOf(permitCase));
    }

    @Override
    public Map<String, Object> complete(WorkItem item, PanelVoteSubmission submission, CurrentUser user) {
        var tally = desk.vote(
                UUID.fromString(item.businessKey()),
                AppealMapper.toDomain(submission.getVote()),
                submission.getReason(),
                user.username());
        return Map.of(
                "upholdVotes", tally.uphold(),
                "dismissVotes", tally.dismiss(),
                "majority", tally.hasMajority());
    }

    private static String reasonOf(PermitCase permitCase) {
        return permitCase.decision().map(Decision::reason).orElseThrow();
    }
}
