package com.softeer.golroom.candidate.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class StayCandidatesTest {

    private static final String BOARD_CODE = "ABCDEFGHJKLM";
    private static final Long REGISTRANT_ID = 2L;
    private static final StayQuery OLD =
            StayQuery.of(LocalDate.of(2026, 9, 25), LocalDate.of(2026, 9, 27), 3);
    private static final StayQuery NOW =
            StayQuery.of(LocalDate.of(2026, 10, 10), LocalDate.of(2026, 10, 12), 3);

    // 같은 숙소를 여러 번 읽지 않으려고 묶는다. 다른 숙소가 한 묶음에 들어가면
    // 한쪽 방을 다른 쪽 목록에서 찾게 되어 멀쩡한 방이 사라진 것으로 잡힌다
    @DisplayName("예전 기준 카드만 숙소별로 묶인다")
    @Test
    void groupsStaleCandidatesByStay() {
        // given : 같은 숙소 두 장은 예전 기준, 다른 숙소 한 장도 예전 기준, 나머지 한 장은 지금 기준
        RoomCandidate roomA = candidate("49688", "177163", OLD);
        RoomCandidate roomB = candidate("49688", "465402", OLD);
        RoomCandidate otherStay = candidate("3000775", "1352814", OLD);
        RoomCandidate upToDate = candidate("49688", "177164", NOW);

        // when
        List<StayCandidates> groups =
                StayCandidates.groupStale(List.of(roomA, roomB, otherStay, upToDate), NOW);

        // then : 숙소 둘이므로 묶음도 둘이고, 지금 기준 카드는 어디에도 들어가지 않는다
        assertThat(groups).hasSize(2);
        assertThat(groups).extracting(StayCandidates::size).containsExactly(2, 1);
        assertThat(groups.get(0).link().stayId()).isEqualTo("49688");
        assertThat(groups.get(1).link().stayId()).isEqualTo("3000775");
    }

    // 재현된 사실: 같은 숙소 두 장 중 한 장이 바뀐 기준의 방 목록에서 빠지자
    // 팔고 있는 나머지 한 장까지 갱신되지 않았다
    @DisplayName("묶음에 사라진 방이 섞여도 나머지 방은 갱신된다")
    @Test
    void refreshesRemainingRoomsWhenOneRoomGone() {
        // given : 두 장을 담았는데 새 기준 목록에는 177163 만 남아 있다
        RoomCandidate stays = candidate("49688", "177163", OLD);
        RoomCandidate gone = candidate("49688", "465402", OLD);
        StayCandidates group = StayCandidates.groupStale(List.of(stays, gone), NOW).get(0);
        ParsedRoom onlyRoom = room("177163", 198_000L);
        String newLink = "https://www.yeogi.com/domestic-accommodations/49688?checkIn=2026-10-10";

        // when
        int handled = group.refreshFrom(stay(onlyRoom), newLink, NOW);

        // then : 두 장 모두 처리됐다고 세어야 remaining 이 실제와 맞는다
        assertThat(handled).isEqualTo(2);

        // then : 팔고 있는 방은 새 가격을 받는다
        assertThat(stays.getPrice().totalWon()).isEqualTo(198_000L);
        assertThat(stays.isStaleFor(NOW)).isFalse();

        // then : 사라진 방은 예약 마감이 되고 더 이상 예전 기준이 아니다
        assertThat(gone.availability()).isEqualTo(CandidateAvailability.SOLD_OUT);
        assertThat(gone.isStaleFor(NOW)).isFalse();
    }

    private RoomCandidate candidate(String stayId, String roomId, StayQuery pricedFor) {
        ParsedRoom room = room(roomId, 242_000L);

        return RoomCandidate.fromLink(BOARD_CODE,
                new AccommodationLink(Platform.YEOGI, stayId), stay(room), room,
                "https://www.yeogi.com/domestic-accommodations/" + stayId,
                REGISTRANT_ID, pricedFor);
    }

    private ParsedRoom room(String roomId, long totalWon) {
        return new ParsedRoom(roomId, "스탠다드 더블",
                new RoomPrice(totalWon, null),
                new CheckInOut("15:00", LocalTime.of(15, 0), "11:00", LocalTime.of(11, 0)),
                new CancellationPolicy(true, null), null, false, null);
    }

    private ParsedStay stay(ParsedRoom room) {
        return new ParsedStay("스카이베이호텔 경포", "강원 강릉시 강문동 258-4", "해변 도보 5분",
                37.8038, 128.9082, null, List.of("수영장"), List.of(room));
    }
}
