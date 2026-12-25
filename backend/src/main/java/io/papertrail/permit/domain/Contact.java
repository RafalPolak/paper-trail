package io.papertrail.permit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** The applicant, as we knew them when they started the application. */
@Embeddable
public record Contact(
        @Column(name = "applicant") String username,
        @Column(name = "applicant_name") String name,
        @Column(name = "applicant_email") String email) {}
