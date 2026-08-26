package com.softeer.golroom.vote.domain;

import com.softeer.golroom.board.domain.Board;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VoteRepository extends JpaRepository<Vote, Long> {

    boolean existsByBoardAndStatus(Board board, VoteStatus status);

    // 후보 도메인이 물을 때 쓴다. Board 엔티티를 넘겨받지 않도록 코드로 조인한다
    boolean existsByBoard_CodeAndStatus(String boardCode, VoteStatus status);

    Optional<Vote> findByShareCode(String shareCode);

    Optional<Vote> findFirstByBoardOrderByIdDesc(Board board);
}
