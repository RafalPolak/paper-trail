package io.papertrail.appeal.domain;

import io.papertrail.shared.ProblemException;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/** The one objection an applicant can raise against a rejection. */
@Entity
public class Appeal {

    @Id
    private UUID applicationId;

    private String grounds;
    private Instant filedAt;
    private String checkedBy;
    private String inadmissibleBecause;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "appeal_panel", joinColumns = @JoinColumn(name = "application_id"))
    @Column(name = "member")
    private Set<String> panel = new HashSet<>();

    /** By member. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "appeal_vote", joinColumns = @JoinColumn(name = "application_id"))
    @MapKeyColumn(name = "member")
    private Map<String, Ballot> ballots = new HashMap<>();

    private String chair;
    private String chairReason;

    @Enumerated(EnumType.STRING)
    private Outcome outcome;

    private Instant decidedAt;

    /**
     * Null until it is stored, which also tells Spring Data that the appeal is new. Every vote changes it,
     * so two votes at the same moment can't both miss that they are the majority.
     */
    @Version
    private Long version;

    protected Appeal() {}

    public Appeal(UUID applicationId, String grounds, Instant now) {
        this.applicationId = applicationId;
        this.grounds = grounds.strip();
        this.filedAt = now;
    }

    public void admit(String clerk) {
        checkedBy = clerk;
    }

    public void refuse(String reason, String clerk) {
        if (reason == null || reason.isBlank()) {
            throw ProblemException.invalid("REASON_MISSING", "Tell the applicant why the appeal is not admissible.");
        }
        checkedBy = clerk;
        inadmissibleBecause = reason.strip();
    }

    public void assemblePanel(Set<String> members) {
        panel.addAll(members);
    }

    public Tally vote(String member, Vote vote, String reason, Instant now) {
        if (!panel.contains(member) || ballots.containsKey(member)) {
            throw new IllegalStateException(member + " can't vote on the appeal of " + applicationId);
        }
        ballots.put(member, new Ballot(vote, reason.strip(), now));
        return new Tally(count(Vote.UPHOLD), count(Vote.DISMISS), count(Vote.REMAND), panel.size());
    }

    private int count(Vote vote) {
        return (int) ballots.values().stream().filter(ballot -> ballot.vote() == vote).count();
    }

    /** The chair decides alone when the panel took too long. */
    public void decideAsChair(String chair, String reason) {
        this.chair = chair;
        chairReason = reason.strip();
    }

    public void conclude(Outcome outcome, Instant now) {
        this.outcome = outcome;
        decidedAt = now;
    }

    /** What the applicant may read about the outcome. Empty as long as there is none. */
    public List<String> reasons() {
        if (outcome == null || outcome == Outcome.WITHDRAWN) {
            return List.of();
        }
        if (inadmissibleBecause != null) {
            return List.of(inadmissibleBecause);
        }
        if (chair != null) {
            return List.of(chairReason);
        }
        // Whoever was outvoted didn't decide. Without a majority, everybody did.
        return ballotsByTime()
                .map(Map.Entry::getValue)
                .filter(ballot -> outcome == Outcome.REMANDED || ballot.vote().outcome() == outcome)
                .map(Ballot::reason)
                .toList();
    }

    /** Oldest first. */
    public List<Map.Entry<String, Ballot>> ballots() {
        return ballotsByTime().toList();
    }

    private Stream<Map.Entry<String, Ballot>> ballotsByTime() {
        return ballots.entrySet().stream()
                .sorted(Comparator.comparing(entry -> entry.getValue().castAt()));
    }

    public String grounds() {
        return grounds;
    }

    public Instant filedAt() {
        return filedAt;
    }

    public Collection<String> panel() {
        return Set.copyOf(panel);
    }

    public Optional<String> checkedBy() {
        return Optional.ofNullable(checkedBy);
    }

    public Optional<String> chair() {
        return Optional.ofNullable(chair);
    }

    public Optional<Outcome> outcome() {
        return Optional.ofNullable(outcome);
    }

    public Optional<Instant> decidedAt() {
        return Optional.ofNullable(decidedAt);
    }
}
