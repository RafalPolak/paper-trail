package io.papertrail.workflow;

/** Starts processes. Takes part in the caller's transaction. */
public interface Processes {

    /**
     * @param processKey ID of the process in its BPMN file, such as {@code pt-enquiry}
     * @param businessKey ID of the case in our own data
     * @param username who caused it, for the engine's history
     */
    void start(String processKey, String businessKey, String username);
}
