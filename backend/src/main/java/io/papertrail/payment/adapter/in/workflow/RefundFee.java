package io.papertrail.payment.adapter.in.workflow;

import io.papertrail.payment.application.PaymentDesk;
import io.papertrail.workflow.ExternalSideEffect;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** Undoes {@link BookFee} when an application is withdrawn. */
@Component("refundFee")
@ExternalSideEffect
class RefundFee implements JavaDelegate {

    private final PaymentDesk desk;

    RefundFee(PaymentDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        desk.refund(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
