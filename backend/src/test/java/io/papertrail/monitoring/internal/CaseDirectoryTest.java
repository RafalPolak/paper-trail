package io.papertrail.monitoring.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Names from all modules in one list, also for cases that none of them knows. */
class CaseDirectoryTest {

    private static final UUID ENQUIRY = UUID.randomUUID();
    private static final UUID APPLICATION = UUID.randomUUID();

    @Test
    void everyModuleKnowsItsOwnCases() {
        var directory = new CaseDirectory(List.of(
                ids -> ids.contains(ENQUIRY) ? Map.of(ENQUIRY.toString(), "EN-1") : Map.of(),
                ids -> ids.contains(APPLICATION) ? Map.of(APPLICATION.toString(), "PT-1") : Map.of()));

        var names = directory.namesOf(List.of(
                Optional.of(ENQUIRY.toString()), Optional.of(APPLICATION.toString()), Optional.empty()));

        assertThat(names).isEqualTo(Map.of(ENQUIRY.toString(), "EN-1", APPLICATION.toString(), "PT-1"));
    }

    @Test
    void aBusinessKeyThatIsNotOursHasNoName() {
        var directory = new CaseDirectory(List.of(ids -> {
            assertThat(ids).isEqualTo(Set.of());
            return Map.of();
        }));

        assertThat(directory.namesOf(List.of(Optional.of("started by hand")))).isEmpty();
    }
}
