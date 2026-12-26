package io.papertrail.renewal.adapter.in.workflow;

import java.util.ArrayList;
import java.util.Collection;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** Collects whom clerks have to contact after all emails are sent. */
@Component("noteUnreachableHolder")
class NoteUnreachableHolder implements JavaDelegate {

    @Override
    @SuppressWarnings("unchecked")
    public void execute(DelegateExecution execution) {
        var unreachable = new ArrayList<>((Collection<String>) execution.getVariable("unreachable"));
        unreachable.add((String) execution.getVariable("permitId"));
        execution.setVariable("unreachable", unreachable);
    }
}
