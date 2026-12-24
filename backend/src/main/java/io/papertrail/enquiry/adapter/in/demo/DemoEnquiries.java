package io.papertrail.enquiry.adapter.in.demo;

import io.papertrail.enquiry.application.EnquiryDesk;
import io.papertrail.enquiry.domain.Applicant;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Fills the clerks' inbox in the demo. Uses the normal use case, so the processes really run. */
@Component
@Profile("demo")
class DemoEnquiries implements ApplicationRunner {

    private static final Applicant ALICE = new Applicant("alice", "Alice Applicant", "alice@paper-trail.example");
    private static final Applicant BOB = new Applicant("bob", "Bob Applicant", "bob@paper-trail.example");

    private final EnquiryDesk desk;

    DemoEnquiries(EnquiryDesk desk) {
        this.desk = desk;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (!desk.findOwn(ALICE.username()).isEmpty()) {
            return;
        }
        desk.submit(
                ALICE,
                "Do I need a permit for a garden shed?",
                "I'd like to put up a wooden shed of about 12 square metres behind my house. Do I need a permit?");
        desk.submit(
                BOB,
                "How long does a review take?",
                "My house is in the heritage zone and I want to replace the windows. How long will the review take?");
        desk.submit(
                ALICE,
                "Which documents do I need for an extension?",
                "We are planning a ground floor extension. Which plans and documents should I prepare?");
    }
}
