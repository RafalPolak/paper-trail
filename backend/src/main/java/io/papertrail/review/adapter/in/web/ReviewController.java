package io.papertrail.review.adapter.in.web;

import io.papertrail.api.generated.ReviewsApi;
import io.papertrail.api.generated.model.Department;
import io.papertrail.api.generated.model.DepartmentalReview;
import io.papertrail.api.generated.model.Recommendation;
import io.papertrail.identity.CaseStaffOnly;
import io.papertrail.review.application.ReviewDesk;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/** What the departments wrote, for case staff only. It influences a decision that is not made yet. */
@RestController
@CaseStaffOnly
class ReviewController implements ReviewsApi {

    private final ReviewDesk desk;

    ReviewController(ReviewDesk desk) {
        this.desk = desk;
    }

    @Override
    public ResponseEntity<List<DepartmentalReview>> listReviews(UUID applicationId) {
        return ResponseEntity.ok(desk.findAll(applicationId).stream()
                .map(review -> new DepartmentalReview(
                        Department.valueOf(review.department().name()),
                        Recommendation.valueOf(review.recommendation().name()),
                        review.comments(),
                        review.reviewer(),
                        review.reviewedAt().atOffset(ZoneOffset.UTC)))
                .toList());
    }
}
