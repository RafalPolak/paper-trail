package io.papertrail.checks;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Passwords come from the environment. A literal one in a file that everybody can read fails the build. */
class NoPasswordsInFilesTest {

    /** A setting such as {@code DB_PASSWORD: secret} or {@code password: secret}, with its value. */
    private static final Pattern PASSWORD = Pattern.compile("(?im)^[ \\t]*\\w*password\\w*:[ \\t]*(\\S.*)$");

    @ParameterizedTest
    @ValueSource(strings = {
        "../compose.yaml",
        "../compose.e2e.yaml",
        "src/main/resources/application.yaml",
        "src/main/resources/application-dev.yaml",
        "src/main/resources/application-demo.yaml"
    })
    void configurationOnlyRefersToPasswords(String file) throws IOException {
        // Either a variable, or a reference to one in the same file.
        assertThat(passwordsIn(file)).allMatch(value -> value.startsWith("${") || value.startsWith("*"));
    }

    /** With a default, a server that somebody forgot to configure would start with a password everybody knows. */
    @Test
    void theBackendHasNoDefaultPassword() throws IOException {
        assertThat(passwordsIn("src/main/resources/application.yaml")).containsExactly("${DB_PASSWORD}");
    }

    @Test
    void theRealmContainsNeitherPasswordsNorSecrets() throws IOException {
        var realm = Files.readString(Path.of("../infra/keycloak/realm-paper-trail.json"));

        assertThat(JsonPath.<List<String>>read(realm, "$.users[*].credentials[*].value"))
                .isNotEmpty()
                .containsOnly("${DEMO_PASSWORD}");
        assertThat(JsonPath.<List<String>>read(realm, "$.clients[*].secret")).isEmpty();
    }

    private static List<String> passwordsIn(String file) throws IOException {
        return PASSWORD.matcher(Files.readString(Path.of(file)))
                .results()
                .map((MatchResult match) -> match.group(1).strip())
                .toList();
    }
}
