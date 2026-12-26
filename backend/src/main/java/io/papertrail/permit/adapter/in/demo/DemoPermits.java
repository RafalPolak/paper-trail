package io.papertrail.permit.adapter.in.demo;

import io.papertrail.permit.ApplicationStatus;
import io.papertrail.permit.PermitType;
import io.papertrail.permit.ProjectData;
import io.papertrail.permit.Region;
import io.papertrail.permit.RiskLevel;
import io.papertrail.permit.Terms;
import io.papertrail.permit.application.PermitDesk;
import io.papertrail.permit.domain.Contact;
import io.papertrail.permit.domain.PermitApplication;
import io.papertrail.permit.domain.PermitApplications;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.stream.Stream;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Alice applied, but forgot the documents. A clerk has to ask for them. She and Bob also have old permits
 * that expire soon, and Bob's email address of that time doesn't work any more. Runs after Alice is verified.
 */
@Component
@Profile("demo")
@Order(2)
class DemoPermits implements ApplicationRunner {

    private static final Contact ALICE = new Contact("alice", "Alice Applicant", "alice@paper-trail.example");
    private static final Contact BOB = new Contact("bob", "Bob Applicant", "bob@former-provider.example");
    private static final Period VALIDITY = Period.ofYears(3);

    private final PermitDesk desk;
    private final PermitApplications applications;
    private final Clock clock;

    DemoPermits(PermitDesk desk, PermitApplications applications, Clock clock) {
        this.desk = desk;
        this.applications = applications;
        this.clock = clock;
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
        addOldPermit(ALICE, "4 Orchard Way, 10115 Riverton", "Turn the barn into a workshop.", 20);
        addOldPermit(BOB, "3 Harbour Street, 10117 Riverton", "New roof with solar panels.", 40);
    }

    /** From before this system existed, so there is no process behind it. */
    private void addOldPermit(Contact holder, String siteAddress, String description, int daysLeft) {
        var issuedOn = LocalDate.now(clock).plusDays(daysLeft).minus(VALIDITY);
        var project = new ProjectData(PermitType.RENOVATION, siteAddress, Region.SOUTH, description, 40_000, false, false);
        var issued = issuedOn.atStartOfDay(ZoneOffset.UTC).toInstant();
        var application = PermitApplication.draft(applications.nextNumber(), holder, project, issued);
        application.submit();
        application.setTerms(new Terms(RiskLevel.LOW, 140));
        Stream.of(
                        ApplicationStatus.AWAITING_PAYMENT,
                        ApplicationStatus.IN_DOCUMENT_CHECK,
                        ApplicationStatus.IN_REVIEW,
                        ApplicationStatus.AWAITING_DECISION)
                .forEach(application::moveTo);
        application.decide(true, null, "oscar", issued);
        application.moveTo(ApplicationStatus.APPROVED);
        application.issuePermit(applications.nextPermitNumber(), issuedOn, VALIDITY);
        applications.save(application);
    }
}
