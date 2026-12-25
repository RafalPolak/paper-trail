package io.papertrail.permit;

import io.papertrail.api.generated.model.Application;
import java.time.ZoneOffset;

/** Translates between the API contract and the domain. */
public final class PermitCaseMapper {

    private PermitCaseMapper() {}

    public static Application toApi(PermitCase permitCase) {
        return new Application(
                permitCase.id(),
                permitCase.reference(),
                io.papertrail.api.generated.model.PermitType.valueOf(
                        permitCase.project().permitType().name()),
                permitCase.project().siteAddress(),
                io.papertrail.api.generated.model.ApplicationStatus.valueOf(
                        permitCase.status().name()),
                permitCase.createdAt().atOffset(ZoneOffset.UTC));
    }

    public static io.papertrail.api.generated.model.Permit toApi(Permit permit) {
        return new io.papertrail.api.generated.model.Permit(permit.number(), permit.issuedOn(), permit.expiresOn());
    }
}
