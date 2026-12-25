package io.papertrail.appeal.adapter.out.persistence;

import io.papertrail.appeal.domain.Appeal;
import io.papertrail.appeal.domain.Appeals;
import java.util.UUID;
import org.springframework.data.repository.Repository;

interface JpaAppeals extends Appeals, Repository<Appeal, UUID> {}
