package io.papertrail.workflow.internal.e2e;

import org.operaton.bpm.engine.ManagementService;
import org.operaton.bpm.engine.OptimisticLockingException;
import org.operaton.bpm.engine.RuntimeService;
import org.operaton.bpm.engine.runtime.Job;
import org.operaton.bpm.engine.runtime.JobQuery;
import org.operaton.bpm.engine.runtime.ProcessInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
 * Lets end-to-end tests skip waiting times and provoke incidents. Open to everyone who can reach it, so it only exists in the
 * {@code e2e} profile, and nginx doesn't forward it.
 */
@RestController
@Profile("e2e")
class E2eController {

    private static final Logger LOG = LoggerFactory.getLogger(E2eController.class);

    private final RuntimeService runtime;
    private final ManagementService management;

    E2eController(RuntimeService runtime, ManagementService management) {
        this.runtime = runtime;
        this.management = management;
        LOG.warn("The e2e profile is on. Everyone who can reach this server can fire timers. Never use it for real work");
    }

    /**
     * Fires one timer of one case right now. Other cases don't notice, so tests can run side by side. When
     * another step of the case finishes at the same moment, it tries again, just like the job executor.
     */
    @Retryable(includes = OptimisticLockingException.class, maxRetries = 5, delay = 50)
    @PostMapping("/e2e/cases/{businessKey}/timers/{timerEventId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void fireTimer(@PathVariable String businessKey, @PathVariable String timerEventId) {
        var timer = jobOf(businessKey, management.createJobQuery().timers().activityId(timerEventId));
        management.executeJob(timer.getId());
    }

    /** Uses up all attempts of the background step that is failing in this case, so it becomes an incident. */
    @PostMapping("/e2e/cases/{businessKey}/attempts")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void useUpAttempts(@PathVariable String businessKey) {
        while (jobOf(businessKey, management.createJobQuery().messages()).getRetries() > 0) {
            try {
                management.executeJob(
                        jobOf(businessKey, management.createJobQuery().messages()).getId());
            } catch (RuntimeException expected) {
                // Counts as one attempt.
            }
        }
    }

    private Job jobOf(String businessKey, JobQuery jobs) {
        var instances = runtime.createProcessInstanceQuery().processInstanceBusinessKey(businessKey).list().stream()
                .map(ProcessInstance::getId)
                .toList();
        return jobs.list().stream()
                .filter(job -> instances.contains(job.getProcessInstanceId()))
                .findFirst()
                .orElseThrow();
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
