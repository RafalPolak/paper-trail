package io.papertrail.permit;

import io.papertrail.api.generated.model.ApplicationData;

/** Translates between the API contract and the domain. */
public final class ProjectDataMapper {

    private ProjectDataMapper() {}

    public static ProjectData toDomain(ApplicationData data) {
        return new ProjectData(
                PermitType.valueOf(data.getPermitType().name()),
                data.getSiteAddress().strip(),
                Region.valueOf(data.getRegion().name()),
                data.getDescription().strip(),
                data.getEstimatedCost(),
                data.getHeritageZone(),
                data.getFloodZone());
    }

    public static ApplicationData toApi(ProjectData project) {
        return new ApplicationData(
                io.papertrail.api.generated.model.PermitType.valueOf(project.permitType().name()),
                project.siteAddress(),
                io.papertrail.api.generated.model.Region.valueOf(project.region().name()),
                project.description(),
                project.estimatedCost(),
                project.heritageZone(),
                project.floodZone());
    }
}
