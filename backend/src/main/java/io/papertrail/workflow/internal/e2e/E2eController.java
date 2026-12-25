package io.papertrail.workflow.internal.e2e;

import org.operaton.bpm.engine.ManagementService;
import org.operaton.bpm.engine.OptimisticLockingException;
import org.operaton.bpm.engine.RuntimeService;
import org.operaton.bpm.engine.runtime.ProcessInstance;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lets end-to-end tests skip waiting times. Open to everyone who can reach it, so it only exists in the
 * {@code e2e} profile, and nginx doesn't forward it.
 */
@RestController
@Profile("e2e")
class E2eController {

    private final RuntimeService runtime;
    private final ManagementService management;

    E2eController(RuntimeService runtime, ManagementService management) {
        this.runtime = runtime;
        this.management = management;
    }

    /**
     * Fires one timer of one case right now. Other cases don't notice, so tests can run side by side. When
     * another step of the case finishes at the same moment, it tries again, just like the job executor.
     */
    @Retryable(includes = OptimisticLockingException.class, maxRetries = 5, delay = 50)
    @PostMapping("/e2e/cases/{businessKey}/timers/{timerEventId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void fireTimer(@PathVariable String businessKey, @PathVariable String timerEventId) {
        var instances = runtime.createProcessInstanceQuery().processInstanceBusinessKey(businessKey).list().stream()
                .map(ProcessInstance::getId)
                .toList();
        var timer = management.createJobQuery().timers().activityId(timerEventId).list().stream()
                .filter(job -> instances.contains(job.getProcessInstanceId()))
                .findFirst()
                .orElseThrow();
        management.executeJob(timer.getId());
    }

    @Bean
    @Order(0)
    static SecurityFilterChain e2eSecurity(HttpSecurity http) throws Exception {
        return http.securityMatcher("/e2e/**")
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .csrf(AbstractHttpConfigurer::disable)
                .build();
    }
}
