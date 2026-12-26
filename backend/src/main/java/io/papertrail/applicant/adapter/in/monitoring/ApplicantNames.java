package io.papertrail.applicant.adapter.in.monitoring;

import io.papertrail.applicant.application.ApplicantDesk;
import io.papertrail.applicant.domain.Profile;
import io.papertrail.monitoring.CaseNames;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Applicants are known by the reference of their profile. */
@Component
class ApplicantNames implements CaseNames {

    private final ApplicantDesk desk;

    ApplicantNames(ApplicantDesk desk) {
        this.desk = desk;
    }

    @Override
    public Map<String, String> namesOf(Set<UUID> caseIds) {
        return desk.findAll(caseIds).stream()
                .collect(Collectors.toMap(profile -> profile.id().toString(), Profile::reference));
    }
}
