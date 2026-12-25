package io.papertrail.review.domain;

import java.util.List;
import java.util.UUID;

/** Where reviews are kept. */
public interface DepartmentalReviews {

    DepartmentalReview save(DepartmentalReview review);

    /** Oldest first. */
    List<DepartmentalReview> findByApplicationIdOrderByReviewedAt(UUID applicationId);
}
