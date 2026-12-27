package io.papertrail.documents.domain;

import io.papertrail.permit.ProjectData;
import java.util.EnumSet;
import java.util.Set;

/** The documents a project can need. */
public enum DocumentType {
    SITE_PLAN,
    FLOOR_PLAN,
    OWNERSHIP_PROOF,
    PHOTOS,
    HERITAGE_STATEMENT;

    /** Which documents a project needs. */
    public static Set<DocumentType> requiredFor(ProjectData project) {
        var required =
                switch (project.permitType()) {
                    case NEW_BUILDING -> EnumSet.of(SITE_PLAN, FLOOR_PLAN, OWNERSHIP_PROOF);
                    case EXTENSION -> EnumSet.of(SITE_PLAN, FLOOR_PLAN, OWNERSHIP_PROOF, PHOTOS);
                    case RENOVATION -> EnumSet.of(OWNERSHIP_PROOF, PHOTOS);
                    case DEMOLITION -> EnumSet.of(SITE_PLAN, OWNERSHIP_PROOF, PHOTOS);
                };
        if (project.heritageZone()) {
            required.add(HERITAGE_STATEMENT);
        }
        return required;
    }
}
