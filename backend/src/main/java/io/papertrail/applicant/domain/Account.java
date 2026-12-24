package io.papertrail.applicant.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** What the sign-in service knows about the person. */
@Embeddable
public record Account(String username, @Column(name = "account_name") String name, String email) {}
