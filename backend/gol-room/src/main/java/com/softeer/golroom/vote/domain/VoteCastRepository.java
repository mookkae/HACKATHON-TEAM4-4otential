package com.softeer.golroom.vote.domain;

import com.softeer.golroom.user.domain.User;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VoteCastRepository extends JpaRepository<VoteCast, Long> {

    List<VoteCast> findByVote(Vote vote);

    Optional<VoteCast> findByVoteAndCandidateIdAndVoter(Vote vote, Long candidateId, User voter);
}
