package io.papertrail.workflow.internal;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.operaton.bpm.engine.RuntimeService;
import org.operaton.bpm.engine.runtime.ProcessInstance;
import org.springframework.stereotype.Component;

/** Finds the case behind a process instance. */
@Component
class BusinessKeys {

    private final RuntimeService runtime;

    BusinessKeys(RuntimeService runtime) {
        this.runtime = runtime;
    }

    /** One query, however many instances. Instances without a business key are left out. */
    Map<String, String> of(Set<String> processInstanceIds) {
        if (processInstanceIds.isEmpty()) {
            return Map.of();
        }
        return runtime.createProcessInstanceQuery().processInstanceIds(processInstanceIds).list().stream()
                .filter(instance -> instance.getBusinessKey() != null)
                .collect(Collectors.toMap(ProcessInstance::getId, ProcessInstance::getBusinessKey));
    }
}
