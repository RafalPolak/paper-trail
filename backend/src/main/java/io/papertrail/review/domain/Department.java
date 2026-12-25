package io.papertrail.review.domain;

import java.util.Locale;

/** Departments that may have a say, see the decision {@code required-reviews}. */
public enum Department {
    FIRE,
    ENVIRONMENT,
    HERITAGE;

    /** @param name as the decision table writes it, such as {@code fire} */
    public static Department of(String name) {
        return valueOf(name.toUpperCase(Locale.ROOT));
    }
}
