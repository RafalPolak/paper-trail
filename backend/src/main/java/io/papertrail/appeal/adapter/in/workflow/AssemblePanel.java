package io.papertrail.appeal.adapter.in.workflow;

import io.papertrail.appeal.application.AppealDesk;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** Chooses the panel and opens the vote. */
@Component("assemblePanel")
class AssemblePanel implements JavaDelegate {

    private final AppealDesk desk;

    AssemblePanel(AppealDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        var members = desk.assemblePanel(UUID.fromString(execution.getProcessBusinessKey()));
        // All counters exist before the first vote, so two votes at the same moment collide and one of them repeats.
        execution.setVariables(Map.of(
                "panel", new ArrayList<>(members), "upholdVotes", 0, "dismissVotes", 0, "majority", false));
    }
}
