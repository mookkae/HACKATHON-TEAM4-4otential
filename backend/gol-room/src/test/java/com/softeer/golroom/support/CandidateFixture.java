package com.softeer.golroom.support;

import com.softeer.golroom.candidate.domain.AccommodationLink;
import com.softeer.golroom.candidate.domain.CancellationPolicy;
import com.softeer.golroom.candidate.domain.CheckInOut;
import com.softeer.golroom.candidate.domain.ParsedRoom;
import com.softeer.golroom.candidate.domain.ParsedStay;
import com.softeer.golroom.candidate.domain.Platform;
import com.softeer.golroom.candidate.domain.RoomCandidate;
import com.softeer.golroom.candidate.domain.RoomPrice;
import com.softeer.golroom.candidate.domain.StayQuery;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

// 투표·코멘트 테스트는 후보가 "있다"는 사실만 필요하고 링크를 읽는 과정은 필요 없다.
// 링크 파싱까지 태우려면 픽스처 로더를 끼워야 해서 시나리오가 후보 등록 이야기로 번진다
public final class CandidateFixture {

    private static final String LINK_URL = "https://www.yeogi.com/domestic-accommodations/49688";
    // 조회 기준을 따지지 않는 테스트가 대부분이라 기본값을 둔다. 기준을 보는 테스트는 넘겨서 쓴다
    private static final StayQuery QUERY =
            StayQuery.of(LocalDate.now().plusDays(30), LocalDate.now().plusDays(32), 4);

    private CandidateFixture() {
    }

    public static RoomCandidate candidate(String boardCode, String externalRoomId,
                                          String stayName, Long totalWon, Long registrantId) {
        return candidate(boardCode, externalRoomId, stayName, totalWon, registrantId, false);
    }

    // 플랫폼에서 방이 다 팔린 후보
    public static RoomCandidate soldOut(String boardCode, String externalRoomId,
                                        String stayName, Long totalWon, Long registrantId) {
        return candidate(boardCode, externalRoomId, stayName, totalWon, registrantId, true);
    }

    private static RoomCandidate candidate(String boardCode, String externalRoomId, String stayName,
                                           Long totalWon, Long registrantId, boolean soldOut) {
        ParsedRoom room = new ParsedRoom(externalRoomId, "스탠다드 더블",
                new RoomPrice(totalWon, null),
                new CheckInOut("15:00", LocalTime.of(15, 0), "11:00", LocalTime.of(11, 0)),
                new CancellationPolicy(true, null), null, soldOut,
                "https://img.example.com/room.jpg");
        ParsedStay stay = new ParsedStay(stayName, "강원 강릉시 강문동 258-4", "해변 도보 5분",
                37.8038, 128.9082, "https://img.example.com/stay.jpg",
                List.of("주차", "사우나"), List.of(room));

        return RoomCandidate.fromLink(boardCode,
                new AccommodationLink(Platform.YEOGI, "49688"), stay, room,
                LINK_URL, registrantId, QUERY);
    }
}
