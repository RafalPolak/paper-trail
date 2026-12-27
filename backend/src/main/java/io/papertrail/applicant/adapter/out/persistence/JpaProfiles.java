package io.papertrail.applicant.adapter.out.persistence;

import io.papertrail.applicant.domain.DocumentType;
import io.papertrail.applicant.domain.Profile;
import io.papertrail.applicant.domain.Profiles;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Table {@code applicant}. The queries find people who register twice. */
interface JpaProfiles extends Profiles, Repository<Profile, UUID> {

    @Override
    @Query("select p from Profile p where p.account.username = :username")
    Optional<Profile> findByUsername(String username);

    @Override
    @Query("""
            select count(p) > 0 from Profile p
            where p.details.documentType = :type
              and p.details.documentNumber = :number
              and p.account.username <> :username
            """)
    boolean isDocumentUsedByOthers(DocumentType type, String number, String username);

    @Override
    @Query("""
            select count(p) > 0 from Profile p
            where lower(p.details.fullName) = lower(:fullName)
              and p.details.dateOfBirth = :dateOfBirth
              and p.account.username <> :username
            """)
    boolean isPersonKnownAsOther(String fullName, LocalDate dateOfBirth, String username);

    @Override
    @Query(value = "select nextval('applicant_number')", nativeQuery = true)
    long nextNumber();
}
