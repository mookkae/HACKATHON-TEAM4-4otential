package com.softeer.golroom.candidate.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomCandidateRepository extends JpaRepository<RoomCandidate, Long> {

    List<RoomCandidate> findAllByBoardCodeOrderByIdDesc(String boardCode);

    boolean existsByBoardCodeAndPlatformAndExternalRoomId(
            String boardCode, Platform platform, String externalRoomId);
}
