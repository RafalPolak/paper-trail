package io.papertrail.support;

import org.operaton.bpm.engine.ProcessEngine;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
public class TestInfrastructure {

    @Bean
    @Primary
    TestMail testMail() {
        return new TestMail();
    }

    @Bean
    TestJobs testJobs(ProcessEngine engine) {
        return new TestJobs(engine);
    }
}
