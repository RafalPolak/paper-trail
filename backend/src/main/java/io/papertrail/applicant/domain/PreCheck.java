package io.papertrail.applicant.domain;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/** The automatic check of a profile. */
public record PreCheck(Set<Finding> findings) {

    private static final int FULL_AGE = 18;

    public static PreCheck of(Profile profile, boolean documentInUse, boolean samePerson, LocalDate today) {
        var details = profile.details();
        var findings = EnumSet.noneOf(Finding.class);
        if (!simplify(details.fullName()).equals(simplify(profile.account().name()))) {
            findings.add(Finding.NAME_DIFFERS);
        }
        if (details.dateOfBirth().plusYears(FULL_AGE).isAfter(today)) {
            findings.add(Finding.UNDER_AGE);
        }
        if (profile.attempt() > 1) {
            findings.add(Finding.REJECTED_BEFORE);
        }
        if (details.documentType() == DocumentType.DRIVING_LICENCE) {
            findings.add(Finding.WEAK_DOCUMENT);
        }
        if (documentInUse) {
            findings.add(Finding.DOCUMENT_IN_USE);
        }
        if (samePerson) {
            findings.add(Finding.SAME_PERSON);
        }
        return new PreCheck(findings);
    }

    public int riskScore() {
        return findings.stream().mapToInt(Finding::risk).sum();
    }

    public boolean duplicateSuspected() {
        return findings.stream().anyMatch(Finding::suggestsDuplicate);
    }

    /** Ignores case, accents and extra spaces, which people type differently from one time to the next. */
    private static String simplify(String name) {
        return Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("\\s+", " ")
                .strip()
                .toLowerCase(Locale.ROOT);
    }
}
