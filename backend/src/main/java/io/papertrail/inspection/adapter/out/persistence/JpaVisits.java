package io.papertrail.inspection.adapter.out.persistence;

import io.papertrail.inspection.domain.Visit;
import io.papertrail.inspection.domain.Visits;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/** Table {@code visit}. */
interface JpaVisits extends Visits, Repository<Visit, UUID> {}
