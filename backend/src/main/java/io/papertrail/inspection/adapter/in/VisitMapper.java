package io.papertrail.inspection.adapter.in;

import io.papertrail.api.generated.model.InspectionOutcome;
import io.papertrail.api.generated.model.SiteVisit;
import io.papertrail.inspection.domain.Visit;
import java.time.ZoneOffset;
import java.util.List;

/** Translates between the API contract and the domain. */
public final class VisitMapper {

    private VisitMapper() {}

    public static List<SiteVisit> toApi(List<Visit> visits) {
        return visits.stream().map(VisitMapper::toApi).toList();
    }

    private static SiteVisit toApi(Visit visit) {
        return new SiteVisit(visit.number(), visit.visitAt().atOffset(ZoneOffset.UTC))
                .outcome(visit.outcome().map(outcome -> InspectionOutcome.valueOf(outcome.name())).orElse(null))
                .report(visit.report().orElse(null))
                .assessment(visit.assessment().orElse(null));
    }
}
