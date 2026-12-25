package io.papertrail.payment.domain;

import java.util.Optional;
import java.util.UUID;

/** Where payments are kept. */
public interface Payments {

    Payment save(Payment payment);

    Optional<Payment> findByApplicationId(UUID applicationId);

    long count();
}
