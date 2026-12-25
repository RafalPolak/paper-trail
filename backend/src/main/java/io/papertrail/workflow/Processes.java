package io.papertrail.workflow;

/** Starts processes and tells them what happened outside. Takes part in the caller's transaction. */
public interface Processes {

    /**
     * @param processKey ID of the process in its BPMN file, such as {@code pt-enquiry}
     * @param businessKey ID of the case in our own data
     * @param username who caused it, for the engine's history
     */
    void start(String processKey, String businessKey, String username);

    /** Starts the process that begins with this message. */
    void startByMessage(ProcessMessage message, String businessKey, String username);

    /** Delivers a message to the process of this case. Fails with a conflict if nothing waits for it any more. */
    void deliver(ProcessMessage message, String businessKey, String username);
}
