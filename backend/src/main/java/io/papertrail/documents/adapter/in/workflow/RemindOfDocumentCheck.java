package io.papertrail.documents.adapter.in.workflow;

import io.papertrail.documents.application.DocumentDesk;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Remind clerks" in {@code pt-document-check}. */
@Component("remindOfDocumentCheck")
@ExternalSideEffect
class RemindOfDocumentCheck implements JavaDelegate {

    private final DocumentDesk desk;

    RemindOfDocumentCheck(DocumentDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        desk.remindClerks(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
