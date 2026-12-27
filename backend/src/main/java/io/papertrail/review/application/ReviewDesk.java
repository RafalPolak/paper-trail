package io.papertrail.review.application;

import io.papertrail.permit.PermitCases;
import io.papertrail.review.domain.Department;
import io.papertrail.review.domain.DepartmentalReview;
import io.papertrail.review.domain.DepartmentalReviews;
import io.papertrail.review.domain.Recommendation;
import io.papertrail.timeline.Timeline;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Collects what the departments think. */
@Service
@Transactional
public class ReviewDesk {

    private final PermitCases permitCases;
    private final DepartmentalReviews reviews;
    private final Timeline timeline;
    private final Clock clock;

    ReviewDesk(PermitCases permitCases, DepartmentalReviews reviews, Timeline timeline, Clock clock) {
        this.permitCases = permitCases;
        this.reviews = reviews;
        this.timeline = timeline;
        this.clock = clock;
    }

    /** One review per department. The table refuses a second one. */
    public void review(
            UUID applicationId,
            Department department,
            Recommendation recommendation,
            String comments,
            String reviewer) {
        reviews.save(new DepartmentalReview(
                applicationId, department, recommendation, comments, reviewer, clock.instant()));
        timeline.record(applicationId.toString(), "DEPARTMENT_REVIEWED", reviewer);
    }

    @Transactional(readOnly = true)
    public List<DepartmentalReview> findAll(UUID applicationId) {
        return reviews.findByApplicationIdOrderByReviewedAt(
                permitCases.getSubmitted(applicationId).id());
    }
}
