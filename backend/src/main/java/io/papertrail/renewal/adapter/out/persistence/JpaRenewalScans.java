package io.papertrail.renewal.adapter.out.persistence;

import io.papertrail.renewal.domain.RenewalScan;
import io.papertrail.renewal.domain.RenewalScans;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/** Table {@code renewal_scan}. */
interface JpaRenewalScans extends RenewalScans, Repository<RenewalScan, UUID> {}
