package io.papertrail.review.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.time.Instant;
import java.util.UUID;

/** What one department thinks. Only staff can read it. */
@Entity
public class DepartmentalReview {

    @Id
    private UUID id;

    private UUID applicationId;

    @Enumerated(EnumType.STRING)
    private Department department;

    @Enumerated(EnumType.STRING)
    private Recommendation recommendation;

    private String comments;
    private String reviewer;
    private Instant reviewedAt;

    protected DepartmentalReview() {}

    public DepartmentalReview(
            UUID applicationId,
            Department department,
            Recommendation recommendation,
            String comments,
            String reviewer,
            Instant now) {
        this.id = UUID.randomUUID();
        this.applicationId = applicationId;
        this.department = department;
        this.recommendation = recommendation;
        this.comments = comments.strip();
        this.reviewer = reviewer;
        this.reviewedAt = now;
    }

    public Department department() {
        return department;
    }

    public Recommendation recommendation() {
        return recommendation;
    }

    public String comments() {
        return comments;
    }

    public String reviewer() {
        return reviewer;
    }

    public Instant reviewedAt() {
        return reviewedAt;
    }
}
