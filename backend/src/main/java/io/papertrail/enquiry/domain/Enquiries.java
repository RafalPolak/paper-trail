package io.papertrail.enquiry.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Where enquiries are kept. */
public interface Enquiries {

    Enquiry save(Enquiry enquiry);

    Optional<Enquiry> findById(UUID id);

    List<Enquiry> findByIdIn(Collection<UUID> ids);

    /** Newest first. */
    List<Enquiry> findByApplicant(String username);

    long nextNumber();
}
