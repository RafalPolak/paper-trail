package io.papertrail.documents.adapter.in.workflow;

import io.papertrail.documents.application.DocumentDesk;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Look for missing documents" in {@code pt-document-check}. It runs before a clerk gets the task. */
@Component("screenDocuments")
class ScreenDocuments implements JavaDelegate {

    private final DocumentDesk desk;

    ScreenDocuments(DocumentDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        desk.screen(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
