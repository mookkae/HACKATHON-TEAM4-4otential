package com.softeer.golroom.vote.domain;

import com.softeer.golroom.board.domain.Board;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VoteRepository extends JpaRepository<Vote, Long> {

    boolean existsByBoardAndStatus(Board board, VoteStatus status);

    // 후보 도메인이 물을 때 쓴다. Board 엔티티를 넘겨받지 않도록 코드로 조인한다
    boolean existsByBoard_CodeAndStatus(String boardCode, VoteStatus status);

    Optional<Vote> findByShareCode(String shareCode);

    Optional<Vote> findFirstByBoardOrderByIdDesc(Board board);

    // 같은 후보를 겹쳐 누르면 존재 확인과 삽입/삭제 사이에 다른 요청이 끼어든다.
    // vote_casts 쪽을 잠그면 그 갭 락이 다른 투표의 같은 후보까지 걸리므로, 이 투표 행만 잠가 직렬화한다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Vote v where v.id = :id")
    Optional<Vote> findByIdForUpdate(@Param("id") Long id);
}
