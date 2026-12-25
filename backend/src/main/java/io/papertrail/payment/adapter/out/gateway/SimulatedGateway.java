package io.papertrail.payment.adapter.out.gateway;

import io.papertrail.payment.domain.PaymentGateway;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Accepts every payment without moving any money. */
@Component
class SimulatedGateway implements PaymentGateway {

    private static final Logger LOG = LoggerFactory.getLogger(SimulatedGateway.class);

    @Override
    public String charge(UUID applicationId, long amount) {
        LOG.info("Simulated a payment of {} euros", amount);
        return "SIM-" + applicationId;
    }

    @Override
    public void refund(UUID applicationId, String receipt) {
        LOG.info("Simulated the refund of {}", receipt);
    }
}
