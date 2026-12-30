package io.papertrail.review.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** What a department wrote, and how the decision table calls the departments. */
class DepartmentalReviewTest {

    private static final Instant NOW = Instant.parse("2026-06-15T12:00:00Z");

    @Test
    void aReviewRemembersWhoWroteIt() {
        var review = new DepartmentalReview(
                UUID.randomUUID(), Department.FIRE, Recommendation.REJECT, " No second exit. ", "fiona", NOW);

        assertThat(review.department()).isEqualTo(Department.FIRE);
        assertThat(review.recommendation()).isEqualTo(Recommendation.REJECT);
        assertThat(review.comments()).isEqualTo("No second exit.");
        assertThat(review.reviewer()).isEqualTo("fiona");
        assertThat(review.reviewedAt()).isEqualTo(NOW);
    }

    @ParameterizedTest
    @CsvSource({"fire, FIRE", "environment, ENVIRONMENT", "heritage, HERITAGE"})
    void departmentsHaveTheNamesFromTheDecisionTable(String name, Department department) {
        assertThat(Department.of(name)).isEqualTo(department);
    }

    @Test
    void anUnknownDepartmentIsAMistakeInTheModel() {
        assertThatThrownBy(() -> Department.of("parks")).isInstanceOf(IllegalArgumentException.class);
    }
}
