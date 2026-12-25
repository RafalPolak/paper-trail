package io.papertrail.appeal;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;

/** Whoever can be chosen for a panel must be able to sign in and vote. */
class AppealBoardTest {

    @Test
    void theBoardInTheSettingsIsTheGroupInKeycloak() throws IOException {
        var settings = new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yaml"))
                .getFirst();
        List<String> group = JsonPath.read(
                Files.readString(Path.of("../infra/keycloak/realm-paper-trail.json")),
                "$.users[?('/appeals-board' in @.groups)].username");

        assertThat(group).isNotEmpty();
        for (int seat = 0; seat < group.size(); seat++) {
            assertThat(settings.getProperty("papertrail.appeals.board[%d]".formatted(seat))).asString().isIn(group);
        }
        assertThat(settings.getProperty("papertrail.appeals.board[%d]".formatted(group.size()))).isNull();
    }
}
