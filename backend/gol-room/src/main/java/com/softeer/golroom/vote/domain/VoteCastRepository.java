package com.softeer.golroom.vote.domain;

import com.softeer.golroom.user.domain.User;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VoteCastRepository extends JpaRepository<VoteCast, Long> {

    List<VoteCast> findByVote(Vote vote);

    boolean existsByVoteAndCandidateIdAndVoter(Vote vote, Long candidateId, User voter);
}
