package io.papertrail.permit.adapter.in.demo;

import io.papertrail.permit.PermitType;
import io.papertrail.permit.ProjectData;
import io.papertrail.permit.Region;
import io.papertrail.permit.application.PermitDesk;
import io.papertrail.permit.domain.Contact;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Alice applied, but forgot the documents. A clerk has to ask for them. Runs after Alice is verified. */
@Component
@Profile("demo")
@Order(2)
class DemoPermits implements ApplicationRunner {

    private static final Contact ALICE = new Contact("alice", "Alice Applicant", "alice@paper-trail.example");

    private final PermitDesk desk;

    DemoPermits(PermitDesk desk) {
        this.desk = desk;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (!desk.findOwn(ALICE.username()).isEmpty()) {
            return;
        }
        var application = desk.draft(ALICE, new ProjectData(
                PermitType.RENOVATION,
                "12 Mill Lane, 10115 Riverton",
                Region.NORTH,
                "Raise the ground floor and renew the cellar after the last flood.",
                48_000,
                false,
                true));
        desk.submit(application.id(), ALICE.username());
    }
}
