package io.papertrail.enquiry.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** The person who asked, as they were known at that moment. */
@Embeddable
public record Applicant(
        @Column(name = "applicant") String username,
        @Column(name = "applicant_name") String name,
        @Column(name = "applicant_email") String email) {}
