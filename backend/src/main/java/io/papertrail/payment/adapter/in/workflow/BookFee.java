package io.papertrail.payment.adapter.in.workflow;

import io.papertrail.payment.application.PaymentDesk;
import java.util.UUID;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** The step "Book fee" in {@code pt-permit-application}. {@link RefundFee} undoes it. */
@Component("bookFee")
class BookFee implements JavaDelegate {

    private final PaymentDesk desk;

    BookFee(PaymentDesk desk) {
        this.desk = desk;
    }

    @Override
    public void execute(DelegateExecution execution) {
        desk.book(UUID.fromString(execution.getProcessBusinessKey()));
    }
}
