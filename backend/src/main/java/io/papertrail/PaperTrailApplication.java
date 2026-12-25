package io.papertrail;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class PaperTrailApplication {

    public static void main(String[] args) {
        // The engine stores local times without a zone. In UTC they mean the same on every machine,
        // and no hour is missing or doubled when the clocks change.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(PaperTrailApplication.class, args);
    }
}
