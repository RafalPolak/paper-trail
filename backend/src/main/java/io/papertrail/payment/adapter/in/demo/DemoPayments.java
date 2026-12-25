package io.papertrail.payment.adapter.in.demo;

import io.papertrail.payment.application.PaymentDesk;
import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.PermitCases;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Alice has paid her fee, so a clerk finds a task right away. Runs after Alice applied. */
@Component
@Profile("demo")
@Order(3)
class DemoPayments implements ApplicationRunner {

    private final PaymentDesk desk;
    private final PermitCases permitCases;

    DemoPayments(PaymentDesk desk, PermitCases permitCases) {
        this.desk = desk;
        this.permitCases = permitCases;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (desk.hasPayments()) {
            return;
        }
        permitCases.findSubmitted(true, 0, 1).cases().stream()
                .filter(permitCase -> permitCase.status() == ApplicationStatus.AWAITING_PAYMENT)
                .forEach(permitCase -> desk.pay(permitCase.id(), permitCase.applicant().username()));
    }
}
