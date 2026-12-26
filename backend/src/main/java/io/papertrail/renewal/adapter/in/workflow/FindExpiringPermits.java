package io.papertrail.renewal.adapter.in.workflow;

import io.papertrail.renewal.application.RenewalDesk;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** Opens the scan if the timer started it, and decides whom to remind. */
@Component("findExpiringPermits")
class FindExpiringPermits implements JavaDelegate {

    private final RenewalDesk desk;

    FindExpiringPermits(RenewalDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        if (execution.getProcessBusinessKey() == null) {
            execution.setProcessBusinessKey(desk.openScan().toString());
        }
        var due = desk.findDue(UUID.fromString(execution.getProcessBusinessKey())).stream()
                .map(UUID::toString)
                .collect(Collectors.toCollection(ArrayList::new));
        execution.setVariables(Map.of("permits", due, "unreachable", new ArrayList<String>()));
    }
}
