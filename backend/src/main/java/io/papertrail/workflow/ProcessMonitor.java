package io.papertrail.workflow;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** What the processes are doing right now, for people who look after the system. */
public interface ProcessMonitor {

    /** @param stuck steps that failed too often and wait for an administrator */
    record Summary(String key, String name, long running, long stuck) {}

    /** @param stuck whether a step failed too often, here or in a process it called */
    record Instance(Optional<String> businessKey, Instant startedAt, boolean stuck) {}

    record Page(List<Instance> items, long total) {}

    /** All processes, in the order of their names. */
    List<Summary> summarize();

    /** Newest first. */
    Page findRunning(String processKey, int page, int size);
}
