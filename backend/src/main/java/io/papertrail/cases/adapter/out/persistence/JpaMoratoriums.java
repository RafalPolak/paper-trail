package io.papertrail.cases.adapter.out.persistence;

import io.papertrail.cases.domain.Moratorium;
import io.papertrail.cases.domain.Moratoriums;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/** Table {@code moratorium}. */
interface JpaMoratoriums extends Moratoriums, Repository<Moratorium, UUID> {}
