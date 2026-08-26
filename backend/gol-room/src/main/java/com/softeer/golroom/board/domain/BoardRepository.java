package com.softeer.golroom.board.domain;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BoardRepository extends JpaRepository<Board, Long> {

    Optional<Board> findByCode(String code);

    // 참여는 세고 나서 넣기 때문에 그 사이에 다른 참여가 끼면 정원을 넘는다.
    // board_members 쪽을 잠그면 인덱스 갭 락이 옆 방까지 걸려 다른 방끼리 서로 기다린다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Board b where b.code = :code")
    Optional<Board> findByCodeForUpdate(@Param("code") String code);

    boolean existsByCode(String code);
}
