package io.papertrail;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** The backend: our API, the business rules and the embedded process engine in one application (ADR-001). */
@SpringBootApplication
public class PaperTrailApplication {

    public static void main(String[] args) {
        // The engine stores local times without a zone. In UTC they mean the same on every machine,
        // and no hour is missing or doubled when the clocks change.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(PaperTrailApplication.class, args);
    }
}
