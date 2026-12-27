package io.papertrail.appeal.adapter.in.workflow;

import io.papertrail.api.generated.model.AppealAdmissibilityContext;
import io.papertrail.api.generated.model.AppealAdmissibilitySubmission;
import io.papertrail.api.generated.model.TaskContext;
import io.papertrail.appeal.application.AppealDesk;
import io.papertrail.appeal.domain.Outcome;
import io.papertrail.identity.CurrentUser;
import io.papertrail.permit.Decision;
import io.papertrail.permit.PermitCase;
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

/** The task "Check admissibility" in {@code pt-appeal}: a clerk decides whether a panel looks at the appeal at all. */
@Component
class AppealAdmissibilityHandler implements TaskActionHandler<AppealAdmissibilitySubmission> {

    private final AppealDesk desk;
    private final PermitCases permitCases;
    private final PermitTaskSubjects subjects;

    AppealAdmissibilityHandler(AppealDesk desk, PermitCases permitCases, PermitTaskSubjects subjects) {
        this.desk = desk;
        this.permitCases = permitCases;
        this.subjects = subjects;
    }

    @Override
    public String formKey() {
        return AppealAdmissibilityContext.FormKeyEnum.PT_APPEAL_ADMISSIBILITY.getValue();
    }

    @Override
    public Class<AppealAdmissibilitySubmission> submissionType() {
        return AppealAdmissibilitySubmission.class;
    }

    @Override
    public Map<String, TaskSubject> describe(Set<String> businessKeys) {
        return subjects.of(businessKeys);
    }

    @Override
    public TaskContext context(WorkItem item) {
        var permitCase = permitCases.getSubmitted(UUID.fromString(item.businessKey()));
        var appeal = desk.get(permitCase.id());
        return new AppealAdmissibilityContext(
                AppealAdmissibilityContext.FormKeyEnum.PT_APPEAL_ADMISSIBILITY,
                permitCase.id(),
                permitCase.applicant().name(),
                ProjectDataMapper.toApi(permitCase.project()),
                appeal.grounds(),
                reasonOf(permitCase),
                appeal.filedAt().atOffset(ZoneOffset.UTC),
                permitCase.decision().orElseThrow().decidedAt().atOffset(ZoneOffset.UTC));
    }

    @Override
    public Map<String, Object> complete(WorkItem item, AppealAdmissibilitySubmission submission, CurrentUser user) {
        desk.check(
                UUID.fromString(item.businessKey()),
                submission.getAdmissible(),
                submission.getReason(),
                user.username());
        return submission.getAdmissible()
                ? Map.of("admissible", true)
                : Map.of("admissible", false, "appealOutcome", Outcome.INADMISSIBLE.name());
    }

    private static String reasonOf(PermitCase permitCase) {
        return permitCase.decision().map(Decision::reason).orElseThrow();
    }
}
