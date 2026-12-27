package io.papertrail.payment.adapter.out.persistence;

import io.papertrail.payment.domain.Payment;
import io.papertrail.payment.domain.Payments;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/** Table {@code payment}. */
interface JpaPayments extends Payments, Repository<Payment, UUID> {}
