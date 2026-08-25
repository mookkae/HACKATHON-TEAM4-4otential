package com.softeer.golroom.vote.domain;

import com.softeer.golroom.board.domain.Board;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VoteRepository extends JpaRepository<Vote, Long> {

    boolean existsByBoardAndStatus(Board board, VoteStatus status);

    Optional<Vote> findByShareCode(String shareCode);
}
