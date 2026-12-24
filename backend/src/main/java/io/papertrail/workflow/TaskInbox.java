package io.papertrail.workflow;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Manual steps of all running processes. Everything here takes part in the caller's transaction. */
public interface TaskInbox {

    record Page(List<WorkItem> items, long total) {}

    /** Tasks this user has claimed, most urgent first. */
    Page findClaimedBy(String username, int page, int size);

    /** Unclaimed tasks of these candidate groups, most urgent first. */
    Page findUnclaimed(Set<String> groups, int page, int size);

    Optional<WorkItem> find(String taskId);

    Set<String> candidateGroups(String taskId);

    void claim(String taskId, String username);

    void release(String taskId, String username);

    /** Completes the task. The process moves on to its next waiting point before this returns. */
    void complete(String taskId, String username, Map<String, Object> variables);
}
