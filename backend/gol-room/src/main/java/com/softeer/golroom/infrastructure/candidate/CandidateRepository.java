package com.softeer.golroom.infrastructure.candidate;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CandidateRepository extends JpaRepository<Candidate, Long> {

    List<Candidate> findByBoardIdAndActiveTrue(Long boardId);

    List<Candidate> findByBoardId(Long boardId);

    Optional<Candidate> findByIdAndBoardId(Long id, Long boardId);
}
