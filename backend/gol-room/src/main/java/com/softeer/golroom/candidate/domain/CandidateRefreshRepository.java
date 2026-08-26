package com.softeer.golroom.candidate.domain;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CandidateRefreshRepository extends JpaRepository<CandidateRefresh, Long> {

    Optional<CandidateRefresh> findByBoardCode(String boardCode);
}
