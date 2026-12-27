package io.papertrail.enquiry.adapter.out.persistence;

import io.papertrail.enquiry.domain.Enquiries;
import io.papertrail.enquiry.domain.Enquiry;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Table {@code enquiry}. */
interface JpaEnquiries extends Enquiries, Repository<Enquiry, UUID> {

    @Override
    @Query("select e from Enquiry e where e.applicant.username = :username order by e.submittedAt desc")
    List<Enquiry> findByApplicant(String username);

    @Override
    @Query(value = "select nextval('enquiry_number')", nativeQuery = true)
    long nextNumber();
}
