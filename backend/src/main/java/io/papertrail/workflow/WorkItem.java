package io.papertrail.workflow;

import java.time.Instant;
import java.util.Optional;

/**
 * A manual step of a running process that waits for a person.
 *
 * @param businessKey ID of the case in our own data
 * @param assignee username of the person who claimed it
 * @param topic tells steps apart that exist several times in the same case, such as one review per department
 */
public record WorkItem(
        String id,
        String name,
        String formKey,
        String businessKey,
        Instant createdAt,
        Optional<Instant> dueAt,
        Optional<String> assignee,
        int priority,
        Optional<String> topic) {

    private static final int NORMAL_PRIORITY = 50;

    public boolean isUrgent() {
        return priority > NORMAL_PRIORITY;
    }

    public boolean isAssignedTo(String username) {
        return assignee.filter(username::equals).isPresent();
    }
}
