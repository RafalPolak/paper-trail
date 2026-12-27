package io.papertrail.review.adapter.out.persistence;

import io.papertrail.review.domain.DepartmentalReview;
import io.papertrail.review.domain.DepartmentalReviews;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/** Table {@code departmental_review}. */
interface JpaDepartmentalReviews extends DepartmentalReviews, Repository<DepartmentalReview, UUID> {}
