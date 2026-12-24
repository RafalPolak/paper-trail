package io.papertrail.applicant.adapter.in;

import io.papertrail.api.generated.model.ApplicantDetails;
import io.papertrail.applicant.domain.DocumentType;
import io.papertrail.applicant.domain.PersonalDetails;

/** Translates between the API contract and the domain. */
public final class ApplicantMapper {

    private ApplicantMapper() {}

    public static PersonalDetails toDomain(ApplicantDetails details) {
        return new PersonalDetails(
                details.getFullName(),
                details.getDateOfBirth(),
                details.getStreet(),
                details.getPostalCode(),
                details.getCity(),
                DocumentType.valueOf(details.getDocumentType().name()),
                details.getDocumentNumber());
    }

    public static ApplicantDetails toApi(PersonalDetails details) {
        return new ApplicantDetails(
                details.fullName(),
                details.dateOfBirth(),
                details.street(),
                details.postalCode(),
                details.city(),
                io.papertrail.api.generated.model.DocumentType.valueOf(details.documentType().name()),
                details.documentNumber());
    }
}
