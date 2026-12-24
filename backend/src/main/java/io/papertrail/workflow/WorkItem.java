package io.papertrail.workflow;

import java.time.Instant;
import java.util.Optional;

/**
 * A manual step of a running process that waits for a person.
 *
 * @param businessKey ID of the case in our own data
 * @param assignee username of the person who claimed it
 */
public record WorkItem(
        String id,
        String name,
        String formKey,
        String businessKey,
        Instant createdAt,
        Optional<Instant> dueAt,
        Optional<String> assignee) {

    public boolean isAssignedTo(String username) {
        return assignee.filter(username::equals).isPresent();
    }
}
