package io.papertrail.appeal.adapter.in;

import io.papertrail.api.generated.model.AppealOutcome;
import io.papertrail.api.generated.model.AppealVote;
import io.papertrail.api.generated.model.CastVote;
import io.papertrail.appeal.domain.Appeal;
import io.papertrail.appeal.domain.Vote;
import java.time.ZoneOffset;
import java.util.List;

/** Translates between the API contract and the domain. */
public final class AppealMapper {

    private AppealMapper() {}

    /** Votes stay secret until there is a decision, so that every member judges alone. */
    public static io.papertrail.api.generated.model.Appeal toApi(Appeal appeal, boolean forStaff) {
        var isDecided = appeal.outcome().isPresent();
        return new io.papertrail.api.generated.model.Appeal(
                        appeal.grounds(),
                        appeal.filedAt().atOffset(ZoneOffset.UTC),
                        appeal.reasons(),
                        forStaff && isDecided ? votes(appeal) : List.of())
                .outcome(appeal.outcome().map(outcome -> AppealOutcome.valueOf(outcome.name())).orElse(null))
                .decidedAt(appeal.decidedAt().map(decidedAt -> decidedAt.atOffset(ZoneOffset.UTC)).orElse(null));
    }

    public static List<CastVote> votes(Appeal appeal) {
        return appeal.ballots().stream()
                .map(entry -> new CastVote(
                        entry.getKey(),
                        AppealVote.valueOf(entry.getValue().vote().name()),
                        entry.getValue().reason(),
                        entry.getValue().castAt().atOffset(ZoneOffset.UTC)))
                .toList();
    }

    public static Vote toDomain(AppealVote vote) {
        return Vote.valueOf(vote.name());
    }
}
