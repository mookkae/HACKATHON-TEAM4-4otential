package com.softeer.golroom.vote.domain;

import com.softeer.golroom.common.domain.BaseTimeEntity;
import com.softeer.golroom.user.domain.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "vote_casts",
        uniqueConstraints = @UniqueConstraint(name = "uk_vote_casts_vote_candidate_voter",
                columnNames = {"vote_id", "candidate_id", "voter_id"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VoteCast extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vote_id")
    private Vote vote;

    // Candidate 는 Port 대상이라 FK 가 아니라 순수 값으로 둔다
    @Column(name = "candidate_id", nullable = false)
    private Long candidateId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "voter_id")
    private User voter;

    private VoteCast(Vote vote, Long candidateId, User voter) {
        this.vote = vote;
        this.candidateId = candidateId;
        this.voter = voter;
    }

    public static VoteCast of(Vote vote, Long candidateId, User voter) {
        return new VoteCast(vote, candidateId, voter);
    }
}
