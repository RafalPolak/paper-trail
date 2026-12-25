package io.papertrail.applicant.adapter.in.demo;

import io.papertrail.applicant.application.ApplicantDesk;
import io.papertrail.applicant.domain.Account;
import io.papertrail.applicant.domain.DocumentType;
import io.papertrail.applicant.domain.PersonalDetails;
import java.time.LocalDate;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Alice passes the automatic check. Bob registers as Robert, so a clerk has to look at him. */
@Component
@Profile("demo")
@Order(1)
class DemoApplicants implements ApplicationRunner {

    private static final Account ALICE = new Account("alice", "Alice Applicant", "alice@paper-trail.example");
    private static final Account BOB = new Account("bob", "Bob Applicant", "bob@paper-trail.example");

    private final ApplicantDesk desk;

    DemoApplicants(ApplicantDesk desk) {
        this.desk = desk;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (desk.findOwn(ALICE.username()).isPresent()) {
            return;
        }
        desk.submit(ALICE, new PersonalDetails(
                "Alice Applicant",
                LocalDate.of(1988, 4, 12),
                "12 Mill Lane",
                "10115",
                "Riverton",
                DocumentType.IDENTITY_CARD,
                "ID-482-913-07"));
        desk.submit(BOB, new PersonalDetails(
                "Robert Applicant",
                LocalDate.of(1975, 11, 3),
                "3 Harbour Street",
                "10117",
                "Riverton",
                DocumentType.DRIVING_LICENCE,
                "DL-7731-2208"));
    }
}
