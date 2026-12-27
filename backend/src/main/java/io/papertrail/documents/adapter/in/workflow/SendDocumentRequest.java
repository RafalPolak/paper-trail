package io.papertrail.documents.adapter.in.workflow;

import io.papertrail.documents.application.DocumentDesk;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Ask applicant for documents" in {@code pt-document-check}. */
@Component("sendDocumentRequest")
@ExternalSideEffect
class SendDocumentRequest implements JavaDelegate {

    private final DocumentDesk desk;

    SendDocumentRequest(DocumentDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        desk.sendRequest(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
