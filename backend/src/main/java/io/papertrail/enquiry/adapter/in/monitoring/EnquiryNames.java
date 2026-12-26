package io.papertrail.enquiry.adapter.in.monitoring;

import io.papertrail.enquiry.application.EnquiryDesk;
import io.papertrail.enquiry.domain.Enquiry;
import io.papertrail.monitoring.CaseNames;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Enquiries are known by their reference. */
@Component
class EnquiryNames implements CaseNames {

    private final EnquiryDesk desk;

    EnquiryNames(EnquiryDesk desk) {
        this.desk = desk;
    }

    @Override
    public Map<String, String> namesOf(Set<UUID> caseIds) {
        return desk.findAll(caseIds).stream()
                .collect(Collectors.toMap(enquiry -> enquiry.id().toString(), Enquiry::reference));
    }
}
