package com.softeer.golroom.candidate.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class StayCandidatesTest {

    private static final String BOARD_CODE = "ABCDEFGHJKLM";
    private static final Long REGISTRANT_ID = 2L;
    private static final StayQuery OLD =
            StayQuery.of(LocalDate.of(2026, 9, 25), LocalDate.of(2026, 9, 27), 3);
    private static final LocalDateTime CHECKED_AT = LocalDateTime.of(2026, 9, 1, 14, 30);
    private static final StayQuery NOW =
            StayQuery.of(LocalDate.of(2026, 10, 10), LocalDate.of(2026, 10, 12), 3);

    // 같은 숙소를 여러 번 읽지 않으려고 묶는다. 다른 숙소가 한 묶음에 들어가면
    // 한쪽 방을 다른 쪽 목록에서 찾게 되어 멀쩡한 방이 사라진 것으로 잡힌다
    @DisplayName("예전 기준이 아닌 카드까지 숙소별로 묶인다")
    @Test
    void groupsAllCandidatesByStay() {
        // given : 같은 숙소 두 장은 예전 기준, 한 장은 이미 지금 기준, 다른 숙소 한 장
        RoomCandidate roomA = candidate("49688", "177163", OLD);
        RoomCandidate roomB = candidate("49688", "465402", OLD);
        RoomCandidate upToDate = candidate("49688", "177164", NOW);
        RoomCandidate otherStay = candidate("3000775", "1352814", OLD);

        // when
        List<StayCandidates> groups =
                StayCandidates.groupAll(List.of(roomA, roomB, upToDate, otherStay));

        // then : 지금 기준 카드도 대상이다 — 일정이 그대로여도 사이트에서 방값이 바뀐다
        assertThat(groups).hasSize(2);
        assertThat(groups).extracting(StayCandidates::size).containsExactly(3, 1);
        assertThat(groups.get(0).link().stayId()).isEqualTo("49688");
        assertThat(groups.get(1).link().stayId()).isEqualTo("3000775");
    }

    // 재현된 사실: 같은 숙소 두 장 중 한 장이 바뀐 기준의 방 목록에서 빠지자
    // 팔고 있는 나머지 한 장까지 갱신되지 않았다
    @DisplayName("일정이 바뀐 카드는 방이 목록에 없으면 예약 마감이 된다")
    @Test
    void refreshesRemainingRoomsWhenOneRoomGone() {
        // given : 두 장을 담았는데 새 기준 목록에는 177163 만 남아 있다
        RoomCandidate stays = candidate("49688", "177163", OLD);
        RoomCandidate gone = candidate("49688", "465402", OLD);
        StayCandidates group = StayCandidates.groupAll(List.of(stays, gone)).get(0);
        ParsedRoom onlyRoom = room("177163", 198_000L);
        String newLink = "https://www.yeogi.com/domestic-accommodations/49688?checkIn=2026-10-10";

        // when
        int handled = group.refreshFrom(stay(onlyRoom), newLink, NOW, CHECKED_AT);

        // then : 두 장 모두 처리됐다고 세어야 remaining 이 실제와 맞는다
        assertThat(handled).isEqualTo(2);

        // then : 팔고 있는 방은 새 가격을 받는다
        assertThat(stays.getPrice().totalWon()).isEqualTo(198_000L);
        assertThat(stays.isStaleFor(NOW)).isFalse();

        // then : 사라진 방은 예약 마감이 되고 더 이상 예전 기준이 아니다
        assertThat(gone.availability()).isEqualTo(CandidateAvailability.SOLD_OUT);
        assertThat(gone.isStaleFor(NOW)).isFalse();
    }

    // 일정을 바꾸지 않는 한 카드는 늘 "지금 기준" 이다.
    // 여기서 조건을 달아 손대지 않으면 진짜 예약된 방을 영영 잡지 못한다
    @DisplayName("일정이 그대로여도 방이 목록에 없으면 예약 마감이 된다")
    @Test
    void marksUnavailableEvenWhenScheduleUnchanged() {
        // given : 두 장 다 지금 기준인데 새 목록에는 177163 만 있다
        RoomCandidate stays = candidate("49688", "177163", NOW);
        RoomCandidate gone = candidate("49688", "465402", NOW);
        StayCandidates group = StayCandidates.groupAll(List.of(stays, gone)).get(0);
        String link = "https://www.yeogi.com/domestic-accommodations/49688?checkIn=2026-10-10";

        // when
        int handled = group.refreshFrom(stay(room("177163", 198_000L)), link, NOW, CHECKED_AT);

        // then
        assertThat(handled).isEqualTo(2);
        assertThat(gone.availability()).isEqualTo(CandidateAvailability.SOLD_OUT);
    }

    // 마감 표시는 영구가 아니다. 사이트가 잠깐 이상해서 빠졌던 방이라면
    // 다음 새로고침에서 다시 보이는 순간 되살아나야 한다
    @DisplayName("마감으로 표시된 방도 다시 보이면 되살아난다")
    @Test
    void restoresWhenRoomAppearsAgain() {
        // given : 한 번 마감으로 표시된 카드
        RoomCandidate candidate = candidate("49688", "177163", NOW);
        StayCandidates group = StayCandidates.groupAll(List.of(candidate)).get(0);
        String link = "https://www.yeogi.com/domestic-accommodations/49688?checkIn=2026-10-10";
        group.refreshFrom(stay(room("465402", 198_000L)), link, NOW, CHECKED_AT);
        assertThat(candidate.availability()).isEqualTo(CandidateAvailability.SOLD_OUT);

        // when : 다음번에 그 방이 목록에 다시 있다
        group.refreshFrom(stay(room("177163", 198_000L)), link, NOW, CHECKED_AT);

        // then
        assertThat(candidate.availability()).isEqualTo(CandidateAvailability.AVAILABLE);
        assertThat(candidate.getPrice().totalWon()).isEqualTo(198_000L);
    }

    // 가격은 총액이라 2박이 10박이 되면 다섯 배가 된다. 조건이 바뀐 카드까지 값 검사로 막으면
    // 일정을 크게 바꾼 방은 영영 갱신되지 않는다
    @DisplayName("일정이 바뀐 카드는 값이 크게 뛰어도 받아들인다")
    @Test
    void acceptsBigJumpWhenScheduleChanged() {
        // given : 예전 기준 24만 2천원짜리 카드
        RoomCandidate candidate = candidate("49688", "177163", OLD);
        StayCandidates group = StayCandidates.groupAll(List.of(candidate)).get(0);
        String link = "https://www.yeogi.com/domestic-accommodations/49688?checkIn=2026-10-10";

        // when : 새 기준으로는 열 배가 넘는다
        int handled = group.refreshFrom(stay(room("177163", 3_000_000L)), link, NOW, CHECKED_AT);

        // then
        assertThat(handled).isEqualTo(1);
        assertThat(candidate.getPrice().totalWon()).isEqualTo(3_000_000L);
    }

    // 조건이 그대로인데 값만 튀면 사이트를 잘못 읽은 것으로 본다
    @DisplayName("일정이 그대로인 카드는 값이 크게 뛰면 손대지 않는다")
    @Test
    void rejectsBigJumpWhenScheduleUnchanged() {
        // given : 지금 기준 24만 2천원짜리 카드
        RoomCandidate candidate = candidate("49688", "177163", NOW);
        StayCandidates group = StayCandidates.groupAll(List.of(candidate)).get(0);
        String link = "https://www.yeogi.com/domestic-accommodations/49688?checkIn=2026-10-10";

        // when
        int handled = group.refreshFrom(stay(room("177163", 3_000_000L)), link, NOW, CHECKED_AT);

        // then : 값도 확인 시각도 그대로다
        assertThat(handled).isZero();
        assertThat(candidate.getPrice().totalWon()).isEqualTo(242_000L);
        assertThat(candidate.getCheckedAt()).isNull();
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
