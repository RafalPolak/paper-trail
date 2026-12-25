package io.papertrail.workflow;

/**
 * A process passed a milestone in its diagram. Listeners run inside the engine's transaction, so the
 * status of the case and the state of its process always change together (ADR-008).
 *
 * @param milestone the new status of the case
 */
public record MilestoneReached(String businessKey, String milestone) {}
