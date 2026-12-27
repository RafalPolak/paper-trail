package io.papertrail.permit.adapter.out.persistence;

import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.domain.PermitApplication;
import io.papertrail.permit.domain.PermitApplications;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Table {@code permit_application}. Both running numbers are sequences, so two people never get the same one. */
interface JpaPermitApplications extends PermitApplications, Repository<PermitApplication, UUID> {

    @Override
    @Query("select a from PermitApplication a where a.applicant.username = :username order by a.createdAt desc")
    List<PermitApplication> findByApplicant(String username);

    @Override
    @Query("""
            select a from PermitApplication a where a.status in :statuses
            order by a.createdAt desc limit :limit offset :offset""")
    List<PermitApplication> findByStatus(Collection<ApplicationStatus> statuses, int offset, int limit);

    @Override
    @Query("""
            select a from PermitApplication a where a.permit.expiresOn between :from and :until
            order by a.permit.expiresOn, a.reference""")
    List<PermitApplication> findExpiring(LocalDate from, LocalDate until);

    @Override
    @Query(value = "select nextval('permit_application_number')", nativeQuery = true)
    long nextNumber();

    @Override
    @Query(value = "select nextval('permit_number')", nativeQuery = true)
    long nextPermitNumber();
}
