package io.papertrail.applicant.domain;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Where profiles are kept. */
public interface Profiles {

    Profile save(Profile profile);

    Optional<Profile> findById(UUID id);

    List<Profile> findByIdIn(Collection<UUID> ids);

    Optional<Profile> findByUsername(String username);

    /** Whether anyone but this user has registered with the document. */
    boolean isDocumentUsedByOthers(DocumentType type, String number, String username);

    /** Whether anyone but this user has registered with this name and date of birth. */
    boolean isPersonKnownAsOther(String fullName, LocalDate dateOfBirth, String username);

    long nextNumber();
}
