package com.softeer.golroom.candidate.domain;

import java.time.LocalTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoomCandidateRepository extends JpaRepository<RoomCandidate, Long> {

    boolean existsByBoardCodeAndPlatformAndExternalRoomId(
            String boardCode, Platform platform, String externalRoomId);

    // 조건을 넘기지 않으면 그 조건은 없는 것으로 본다. 조합마다 메서드를 두면 여덟 개가 된다.
    //
    // order by 를 여기 두면 안 된다. 스프링 데이터가 쿼리의 order by 를 먼저 쓰고 그 뒤에
    // Pageable 의 Sort 를 이어 붙여서, 여기 적은 것이 1순위 키가 되고 화면이 고른 정렬은 밀려난다.
    // 정렬은 CandidateSort 가 Sort 로만 준다.
    //
    // 체크인·체크아웃 시각을 읽지 못한 후보는 시간 조건을 걸면 빠진다.
    // 조건을 만족하는지 알 수 없는 것을 만족한다고 볼 수는 없다
    @Query(value = """
            select c from RoomCandidate c
            where c.boardCode = :boardCode
              and (:freeCancellation is null
                   or c.cancellationPolicy.free = :freeCancellation)
              and (:checkInBefore is null or c.checkInOut.checkInFrom <= :checkInBefore)
              and (:checkOutAfter is null or c.checkInOut.checkOutUntil >= :checkOutAfter)
            """,
            countQuery = """
            select count(c) from RoomCandidate c
            where c.boardCode = :boardCode
              and (:freeCancellation is null
                   or c.cancellationPolicy.free = :freeCancellation)
              and (:checkInBefore is null or c.checkInOut.checkInFrom <= :checkInBefore)
              and (:checkOutAfter is null or c.checkInOut.checkOutUntil >= :checkOutAfter)
            """)
    Page<RoomCandidate> findPage(@Param("boardCode") String boardCode,
                                 @Param("freeCancellation") Boolean freeCancellation,
                                 @Param("checkInBefore") LocalTime checkInBefore,
                                 @Param("checkOutAfter") LocalTime checkOutAfter,
                                 Pageable pageable);
}
