package io.papertrail.renewal.adapter.in.workflow;

import io.papertrail.api.generated.model.ContactHolderContext;
import io.papertrail.api.generated.model.ContactHolderSubmission;
import io.papertrail.api.generated.model.TaskContext;
import io.papertrail.identity.CurrentUser;
import io.papertrail.permit.PermitTaskSubjects;
import io.papertrail.renewal.application.RenewalDesk;
import io.papertrail.tasks.TaskActionHandler;
import io.papertrail.tasks.TaskSubject;
import io.papertrail.workflow.WorkItem;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** The task "Contact permit holder" in {@code pt-permit-renewal-reminders}, for holders whose email came back. */
@Component
class ContactHolderHandler implements TaskActionHandler<ContactHolderSubmission> {

    private final RenewalDesk desk;
    private final PermitTaskSubjects subjects;

    ContactHolderHandler(RenewalDesk desk, PermitTaskSubjects subjects) {
        this.desk = desk;
        this.subjects = subjects;
    }

    @Override
    public String formKey() {
        return ContactHolderContext.FormKeyEnum.PT_CONTACT_HOLDER.getValue();
    }

    @Override
    public Class<ContactHolderSubmission> submissionType() {
        return ContactHolderSubmission.class;
    }

    /** One scan leads to many tasks, each about another application. */
    @Override
    public String caseOf(WorkItem item) {
        return item.topic().orElseThrow();
    }

    @Override
    public Map<String, TaskSubject> describe(Set<String> caseIds) {
        return subjects.of(caseIds);
    }

    @Override
    public TaskContext context(WorkItem item) {
        var holder = desk.holderOf(UUID.fromString(caseOf(item)));
        var permitCase = holder.permitCase();
        var permit = permitCase.permit().orElseThrow();
        return new ContactHolderContext(
                        ContactHolderContext.FormKeyEnum.PT_CONTACT_HOLDER,
                        permitCase.id(),
                        permitCase.applicant().name(),
                        permit.number(),
                        permitCase.project().siteAddress(),
                        permit.expiresOn(),
                        permitCase.applicant().email())
                .postalAddress(holder.postalAddress().orElse(null));
    }

    @Override
    public Map<String, Object> complete(WorkItem item, ContactHolderSubmission submission, CurrentUser user) {
        desk.recordContact(
                UUID.fromString(caseOf(item)), submission.getReached(), submission.getNote(), user.username());
        return Map.of();
    }
}
