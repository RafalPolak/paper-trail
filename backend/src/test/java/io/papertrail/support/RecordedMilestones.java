package io.papertrail.support;

import java.util.ArrayList;
import java.util.List;
import org.operaton.bpm.engine.delegate.DelegateExecution;

/** Stands in for the {@code milestones} bean in process tests and remembers what was reached. */
public class RecordedMilestones {

    private final List<String> reached = new ArrayList<>();

    public void reached(DelegateExecution execution, String milestone) {
        reached.add(milestone);
    }

    public List<String> all() {
        return List.copyOf(reached);
    }
}
