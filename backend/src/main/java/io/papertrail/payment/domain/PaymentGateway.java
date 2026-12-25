package io.papertrail.payment.domain;

import java.util.UUID;

/** The provider that moves the money. Calling it twice for the same application moves it only once. */
public interface PaymentGateway {

    /**
     * @param amount in whole euros
     * @return the provider's receipt
     */
    String charge(UUID applicationId, long amount);

    void refund(UUID applicationId, String receipt);
}
