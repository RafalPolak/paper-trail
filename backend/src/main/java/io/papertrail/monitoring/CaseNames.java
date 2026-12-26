package io.papertrail.monitoring;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Tells administrators what people call a case. The monitor only knows business keys, so every module
 * with cases of its own provides one of these.
 */
public interface CaseNames {

    /** @return names such as {@code PT-2026-000001} by business key, only for the cases of this module */
    Map<String, String> namesOf(Set<UUID> caseIds);
}
