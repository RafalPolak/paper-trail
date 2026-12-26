package io.papertrail.workflow;

import io.papertrail.workflow.ProcessViews.ProcessView;
import java.util.List;

/** Translates between the API contract and the domain. */
public final class ProcessViewMapper {

    private ProcessViewMapper() {}

    public static List<io.papertrail.api.generated.model.ProcessView> toApi(List<ProcessView> views) {
        return views.stream()
                .map(view -> new io.papertrail.api.generated.model.ProcessView(
                        view.name(),
                        view.over(),
                        view.diagram(),
                        List.copyOf(view.active()),
                        List.copyOf(view.completed()),
                        List.copyOf(view.failed())))
                .toList();
    }
}
