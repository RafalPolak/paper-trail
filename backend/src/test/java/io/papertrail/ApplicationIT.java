package io.papertrail;

import static org.assertj.core.api.Assertions.assertThat;

import io.papertrail.support.PostgresContainer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.TimeZone;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.springframework.boot.SpringApplication;

/** Starts the backend the way production does, through {@code main}, with the production configuration. */
class ApplicationIT {

    private final TimeZone zoneOfThisMachine = TimeZone.getDefault();

    @AfterEach
    void restoreTimeZone() {
        TimeZone.setDefault(zoneOfThisMachine);
    }

    @Test
    void startsWithTheProductionConfiguration() throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Warsaw"));
        var running = SpringApplication.from(PaperTrailApplication::main)
                .with(PostgresContainer.class)
                .run("--server.port=0", "--spring.flyway.locations=classpath:db/migration,classpath:db/checks");

        try (var context = running.getApplicationContext()) {
            assertThat(TimeZone.getDefault().getID()).as("the engine stores local times").isEqualTo("UTC");
            var engine = (ProcessEngineConfigurationImpl)
                    context.getBean(ProcessEngine.class).getProcessEngineConfiguration();
            assertThat(engine.getDatabaseSchemaUpdate()).isEqualTo("false");
            assertThat(engine.isAuthorizationEnabled()).isFalse();
            assertThat(engine.isEnforceHistoryTimeToLive()).isTrue();
            assertThat(engine.getLoggingContextBusinessKey()).as("case ID in log lines").isEqualTo("businessKey");
            assertThat(engine.getJobExecutor().isActive()).isTrue();

            var port = context.getEnvironment().getRequiredProperty("local.server.port");
            assertThat(get(port, "/actuator/health").statusCode()).isEqualTo(200);
            assertThat(get(port, "/api/me").statusCode()).isEqualTo(401);
            assertThat(get(port, "/actuator/metrics").statusCode()).isEqualTo(401);
            assertThat(get(port, "/actuator/env").statusCode()).as("not exposed").isEqualTo(401);
            assertThat(post(port, "/e2e/cases/1/timers/2").statusCode()).as("only for tests").isEqualTo(401);
            assertThat(get(port, "/engine-rest/engine").statusCode()).as("engine REST API").isEqualTo(401);
        }
    }

    private static HttpResponse<String> get(String port, String path) throws Exception {
        return send(port, path, HttpRequest.newBuilder().GET());
    }

    private static HttpResponse<String> post(String port, String path) throws Exception {
        return send(port, path, HttpRequest.newBuilder().POST(HttpRequest.BodyPublishers.noBody()));
    }

    private static HttpResponse<String> send(String port, String path, HttpRequest.Builder request) throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            var uri = URI.create("http://localhost:" + port + path);
            return client.send(request.uri(uri).build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
