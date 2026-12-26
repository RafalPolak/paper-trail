package io.papertrail.workflow;

import java.util.List;
import java.util.Set;

/** Shows how far the processes behind a case are. */
public interface ProcessViews {

    /**
     * One process with its diagram.
     *
     * @param over whether it has ended, one way or the other
     * @param diagram the BPMN file this process runs on, which may be older than the current one
     * @param active IDs of the elements where the process is right now
     * @param failed steps that failed too often and wait for an administrator
     */
    record ProcessView(
            String name,
            boolean over,
            String diagram,
            Set<String> active,
            Set<String> completed,
            Set<String> failed) {}

    /** The main process first, then those it called. If one was called again, only its latest run. */
    List<ProcessView> of(String businessKey);
}
