package io.papertrail.enquiry.adapter.in.workflow;

import io.papertrail.api.generated.model.AnswerEnquiryContext;
import io.papertrail.api.generated.model.AnswerEnquirySubmission;
import io.papertrail.api.generated.model.TaskContext;
import io.papertrail.enquiry.application.EnquiryDesk;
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

/** The task "Answer enquiry" in {@code pt-enquiry}. */
@Component
class AnswerEnquiryHandler implements TaskActionHandler<AnswerEnquirySubmission> {

    private final EnquiryDesk desk;

    AnswerEnquiryHandler(EnquiryDesk desk) {
        this.desk = desk;
    }

    @Override
    public String formKey() {
        return AnswerEnquiryContext.FormKeyEnum.PT_ANSWER_ENQUIRY.getValue();
    }

    @Override
    public Class<AnswerEnquirySubmission> submissionType() {
        return AnswerEnquirySubmission.class;
    }

    @Override
    public Map<String, TaskSubject> describe(Set<String> businessKeys) {
        return desk.findAll(businessKeys.stream().map(UUID::fromString).toList()).stream()
                .collect(Collectors.toMap(
                        enquiry -> enquiry.id().toString(),
                        enquiry -> new TaskSubject(enquiry.reference(), enquiry.subject())));
    }

    @Override
    public TaskContext context(WorkItem item) {
        var enquiry = desk.get(UUID.fromString(item.businessKey()));
        return new AnswerEnquiryContext(
                AnswerEnquiryContext.FormKeyEnum.PT_ANSWER_ENQUIRY,
                enquiry.applicant().name(),
                enquiry.question(),
                enquiry.submittedAt().atOffset(ZoneOffset.UTC));
    }

    /** The process has only one way forward, so it needs no variables. */
    @Override
    public Map<String, Object> complete(WorkItem item, AnswerEnquirySubmission submission, CurrentUser user) {
        desk.answer(UUID.fromString(item.businessKey()), submission.getAnswer(), user.username());
        return Map.of();
    }
}
