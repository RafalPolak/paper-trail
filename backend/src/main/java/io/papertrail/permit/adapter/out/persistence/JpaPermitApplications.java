package io.papertrail.permit.adapter.out.persistence;

import io.papertrail.permit.domain.PermitApplication;
import io.papertrail.permit.domain.PermitApplications;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface JpaPermitApplications extends PermitApplications, Repository<PermitApplication, UUID> {

    @Override
    @Query("select a from PermitApplication a where a.applicant.username = :username order by a.createdAt desc")
    List<PermitApplication> findByApplicant(String username);

    @Override
    @Query(value = "select nextval('permit_application_number')", nativeQuery = true)
    long nextNumber();
}
