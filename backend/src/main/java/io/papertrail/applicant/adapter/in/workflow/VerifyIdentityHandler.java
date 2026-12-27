package io.papertrail.applicant.adapter.in.workflow;

import io.papertrail.api.generated.model.IdentityFinding;
import io.papertrail.api.generated.model.TaskContext;
import io.papertrail.api.generated.model.VerifyIdentityContext;
import io.papertrail.api.generated.model.VerifyIdentitySubmission;
import io.papertrail.applicant.adapter.in.ApplicantMapper;
import io.papertrail.applicant.application.ApplicantDesk;
import io.papertrail.identity.CurrentUser;
import io.papertrail.tasks.TaskActionHandler;
import io.papertrail.tasks.TaskSubject;
import io.papertrail.workflow.WorkItem;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** The task "Verify identity" in {@code pt-applicant-verification}, for profiles that raised doubts. */
@Component
class VerifyIdentityHandler implements TaskActionHandler<VerifyIdentitySubmission> {

    private final ApplicantDesk desk;

    VerifyIdentityHandler(ApplicantDesk desk) {
        this.desk = desk;
    }

    @Override
    public String formKey() {
        return VerifyIdentityContext.FormKeyEnum.PT_VERIFY_IDENTITY.getValue();
    }

    @Override
    public Class<VerifyIdentitySubmission> submissionType() {
        return VerifyIdentitySubmission.class;
    }

    @Override
    public Map<String, TaskSubject> describe(Set<String> businessKeys) {
        return desk.findAll(businessKeys.stream().map(UUID::fromString).toList()).stream()
                .collect(Collectors.toMap(
                        profile -> profile.id().toString(),
                        profile -> new TaskSubject(profile.reference(), profile.details().fullName())));
    }

    @Override
    public TaskContext context(WorkItem item) {
        var profile = desk.get(UUID.fromString(item.businessKey()));
        return new VerifyIdentityContext(
                VerifyIdentityContext.FormKeyEnum.PT_VERIFY_IDENTITY,
                profile.account().name(),
                ApplicantMapper.toApi(profile.details()),
                profile.findings().stream()
                        .sorted()
                        .map(finding -> IdentityFinding.valueOf(finding.name()))
                        .toList(),
                profile.submittedAt().atOffset(ZoneOffset.UTC));
    }

    @Override
    public Map<String, Object> complete(WorkItem item, VerifyIdentitySubmission submission, CurrentUser user) {
        var profileId = UUID.fromString(item.businessKey());
        if (submission.getVerified()) {
            desk.confirmIdentity(profileId, user.username());
        } else {
            desk.rejectIdentity(profileId, submission.getReason(), user.username());
        }
        return Map.of("identityVerified", submission.getVerified());
    }
}
