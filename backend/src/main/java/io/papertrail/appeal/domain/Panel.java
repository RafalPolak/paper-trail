package io.papertrail.appeal.domain;

import io.papertrail.shared.ProblemException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Chooses who decides about an appeal. */
public final class Panel {

    /** Odd, so that two votes against one are possible. */
    static final int SIZE = 3;

    private Panel() {}

    /**
     * @param excluded people who decided about the application before. Nobody judges their own decision.
     * @param turn grows with every appeal, so that everybody on the board gets their share
     */
    public static Set<String> choose(List<String> board, Set<String> excluded, long turn) {
        var eligible = board.stream().filter(member -> !excluded.contains(member)).toList();
        if (eligible.size() < SIZE) {
            throw ProblemException.conflict(
                    "PANEL_TOO_SMALL", "Not enough board members can judge this appeal. Ask an administrator.");
        }
        return IntStream.range(0, SIZE)
                .mapToObj(seat -> eligible.get((int) ((turn + seat) % eligible.size())))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
