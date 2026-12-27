package io.papertrail.appeal.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Who may vote, when a majority is reached, and which reasons the applicant gets to read. */
class AppealTest {

    private static final Instant NOW = Instant.parse("2026-06-15T12:00:00Z");

    private final Appeal appeal = new Appeal(UUID.randomUUID(), "  The windows are smaller than you think.  ", NOW);

    @BeforeEach
    void assemblePanel() {
        appeal.assemblePanel(Set.of("paula", "peter", "petra"));
    }

    @Test
    void aNewAppealIsOpen() {
        assertThat(appeal.grounds()).isEqualTo("The windows are smaller than you think.");
        assertThat(appeal.filedAt()).isEqualTo(NOW);
        assertThat(appeal.outcome()).isEmpty();
        assertThat(appeal.decidedAt()).isEmpty();
        assertThat(appeal.checkedBy()).isEmpty();
        assertThat(appeal.chair()).isEmpty();
        assertThat(appeal.reasons()).isEmpty();
        assertThat(appeal.panel()).containsExactlyInAnyOrder("paula", "peter", "petra");
    }

    @Test
    void votesAreCounted() {
        assertThat(vote("paula", Vote.UPHOLD, 1)).isEqualTo(new Tally(1, 0, 0, 3));
        assertThat(vote("peter", Vote.DISMISS, 2)).isEqualTo(new Tally(1, 1, 0, 3));
        assertThat(vote("petra", Vote.REMAND, 3)).isEqualTo(new Tally(1, 1, 1, 3));

        assertThat(appeal.ballots()).extracting(Map.Entry::getKey).containsExactly("paula", "peter", "petra");
    }

    @Test
    void onlyThePanelVotesAndOnlyOnce() {
        vote("paula", Vote.UPHOLD, 1);

        assertThatThrownBy(() -> vote("paula", Vote.UPHOLD, 2)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> vote("quinn", Vote.UPHOLD, 2)).hasMessageContaining("quinn can't vote");
    }

    @Test
    void theReasonsOfTheMajorityCount() {
        vote("petra", Vote.DISMISS, 1);
        vote("paula", Vote.UPHOLD, 2);
        vote("peter", Vote.DISMISS, 3);
        assertThat(appeal.reasons()).as("before the outcome").isEmpty();

        appeal.conclude(Outcome.DISMISSED, NOW);

        assertThat(appeal.outcome()).contains(Outcome.DISMISSED);
        assertThat(appeal.decidedAt()).contains(NOW);
        assertThat(appeal.reasons()).containsExactly("Reason of petra", "Reason of peter");
    }

    @Test
    void withoutAMajorityAllReasonsCount() {
        vote("petra", Vote.DISMISS, 1);
        vote("paula", Vote.UPHOLD, 2);
        vote("peter", Vote.REMAND, 3);

        appeal.conclude(Outcome.REMANDED, NOW);

        assertThat(appeal.reasons()).hasSize(3);
    }

    @Test
    void theChairOverrulesVotesThatCameTooLate() {
        vote("petra", Vote.DISMISS, 1);
        appeal.decideAsChair("charles", " I trust the applicant. ");
        appeal.conclude(Outcome.UPHELD, NOW);

        assertThat(appeal.chair()).contains("charles");
        assertThat(appeal.reasons()).containsExactly("I trust the applicant.");
    }

    @Test
    void aWithdrawnAppealNeedsNoReasons() {
        vote("petra", Vote.DISMISS, 1);

        appeal.conclude(Outcome.WITHDRAWN, NOW);

        assertThat(appeal.reasons()).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void aClerkWhoRefusesHasToSayWhy(String nothing) {
        assertThatThrownBy(() -> appeal.refuse(nothing, "carol")).hasMessageContaining("Tell the applicant");

        appeal.refuse(" It is about another house. ", "carol");
        appeal.conclude(Outcome.INADMISSIBLE, NOW);

        assertThat(appeal.checkedBy()).contains("carol");
        assertThat(appeal.reasons()).containsExactly("It is about another house.");
    }

    private Tally vote(String member, Vote vote, int minute) {
        return appeal.vote(member, vote, " Reason of %s ".formatted(member), NOW.plusSeconds(60L * minute));
    }
}
