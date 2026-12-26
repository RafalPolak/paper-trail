package io.papertrail.renewal.adapter.in.workflow;

import io.papertrail.renewal.application.RenewalDesk;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** Counts how many holders know about the end of their permit. */
@Component("recordRenewalSummary")
class RecordRenewalSummary implements JavaDelegate {

    private final RenewalDesk desk;

    RecordRenewalSummary(RenewalDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        desk.finish(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
