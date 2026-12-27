package io.papertrail.appeal.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The choice of a panel: always three, never someone who decided before, and everybody in turn. */
class PanelTest {

    private static final List<String> BOARD = List.of("paula", "peter", "petra", "quinn");

    @Test
    void everybodyGetsTheirShare() {
        var seats = LongStream.range(0, 4).mapToObj(turn -> Panel.choose(BOARD, Set.of(), turn)).toList();

        assertThat(seats).allSatisfy(panel -> assertThat(panel).hasSize(3));
        assertThat(BOARD).allSatisfy(
                member -> assertThat(seats).filteredOn(panel -> panel.contains(member)).hasSize(3));
        assertThat(Panel.choose(BOARD, Set.of(), 1)).containsExactly("peter", "petra", "quinn");
    }

    @Test
    void nobodyJudgesTheirOwnDecision() {
        assertThat(Panel.choose(BOARD, Set.of("petra", "oscar"), 7)).containsExactlyInAnyOrder("paula", "peter", "quinn");
    }

    @Test
    void aPanelNeedsThreePeople() {
        assertThatThrownBy(() -> Panel.choose(BOARD, Set.of("petra", "paula"), 0)).hasMessageContaining("Not enough");
    }

    @ParameterizedTest
    @CsvSource({
        "0,0,0,3,false",
        "1,1,0,3,false",
        "1,1,1,3,false",
        "2,0,0,3,true",
        "0,2,1,3,true",
        "1,0,2,3,true",
        // Exactly half is not enough
        "2,2,0,4,false",
        "3,1,0,4,true"
    })
    void moreThanHalfIsAMajority(int uphold, int dismiss, int remand, int panelSize, boolean expected) {
        assertThat(new Tally(uphold, dismiss, remand, panelSize).hasMajority()).isEqualTo(expected);
    }
}
