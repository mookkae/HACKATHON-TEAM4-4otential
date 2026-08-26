package com.softeer.golroom.candidate.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.softeer.golroom.common.exception.BusinessException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RoomCandidateTest {

    private static final String BOARD_CODE = "ABCDEFGHJKLM";
    private static final Long OWNER_ID = 1L;
    private static final Long MEMBER_ID = 2L;
    private static final Long STRANGER_ID = 3L;
    private static final StayQuery QUERY =
            StayQuery.of(LocalDate.of(2026, 9, 6), LocalDate.of(2026, 9, 8), 4);
    private static final String LINK_URL =
            "https://www.yeogi.com/domestic-accommodations/49688?checkIn=2026-09-06";

    // 카드에 뜨는 항목이 열넷이라 하나쯤 빠뜨리기 쉽고,
    // 빠뜨리면 화면에서 빈칸으로만 보여 원인을 찾기 어렵다
    @DisplayName("링크와 읽어온 방으로 카드의 표시 항목이 채워진다")
    @Test
    void fillsCardFieldsFromParsedRoom() {
        // given & when
        RoomCandidate candidate = candidate(MEMBER_ID);

        // then : 플랫폼 뱃지, 숙소명, 방 이름, 위치 설명이 카드 윗줄을 만든다
        assertThat(candidate.getPlatform()).isEqualTo(Platform.YEOGI);
        assertThat(candidate.getStayName()).isEqualTo("스카이베이호텔 경포");
        assertThat(candidate.getRoomName()).isEqualTo("스탠다드 더블");
        assertThat(candidate.getLocationDescription()).isEqualTo("해변 도보 5분");

        // then : 정가와 판매가가 함께 있어야 카드에 취소선 가격이 그려진다
        assertThat(candidate.getPrice().totalWon()).isEqualTo(242_000L);
        assertThat(candidate.getPrice().discountRate()).isEqualTo(56);

        // then : 아랫줄의 취소정책과 체크인/아웃
        assertThat(candidate.getCancellationPolicy().displayText()).isEqualTo("무료취소 - 9월 3일 23:59까지");
        assertThat(candidate.getCheckInOut().checkInText()).isEqualTo("15:00");
        assertThat(candidate.getCheckInOut().checkInFrom()).isEqualTo(LocalTime.of(15, 0));

        // then : "최화진 등록" 자리
        assertThat(candidate.getRegistrantId()).isEqualTo(MEMBER_ID);

        // then : 편의시설과 혜택은 링크를 다시 부르지 않으면 되살릴 수 없으므로 카드에 남긴다
        assertThat(candidate.getAmenities()).containsExactly("수영장", "사우나");
        assertThat(candidate.getBenefit()).isEqualTo("7% 쿠폰 적용가");
    }

    // 표와 코멘트가 candidateId 로만 후보를 가리키므로, 행이 사라지면 둘 다 고아가 된다
    @DisplayName("후보를 지우면 지워진 상태가 된다")
    @Test
    void marksDeletedOnRemove() {
        // given
        RoomCandidate candidate = candidate(MEMBER_ID);

        // when
        candidate.remove(MEMBER_ID, OWNER_ID);

        // then
        assertThat(candidate.isDeleted()).isTrue();
    }

    // 지워진 카드가 목록에 흐리게 그대로 보이므로 같은 요청이 두 번 올 수 있다
    @DisplayName("이미 지워진 후보는 다시 지울 수 없다")
    @Test
    void rejectsRemovingTwice() {
        // given
        RoomCandidate candidate = candidate(MEMBER_ID);
        candidate.remove(MEMBER_ID, OWNER_ID);

        // when & then
        assertThatThrownBy(() -> candidate.remove(MEMBER_ID, OWNER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("후보를 찾을 수 없습니다");
    }

    // 같은 방을 다시 올리는 요청은 하나다. 살아 있으면 중복이고, 지워져 있으면 되살리기다
    @DisplayName("살아 있는 후보는 되살릴 수 없다")
    @Test
    void rejectsRestoringLiveCandidate() {
        // given
        RoomCandidate candidate = candidate(MEMBER_ID);

        // when & then
        assertThatThrownBy(() -> candidate.restore(MEMBER_ID, OWNER_ID, stay(), room(), LINK_URL, QUERY, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("이미 등록된 숙소");
    }

    // 지운 사람이 아닌 제3의 참여자가 같은 링크를 올릴 수 있다.
    // 이때 중복(409)이 아니라 되살릴 권한이 없다(403)고 알려야 한다
    @DisplayName("등록자도 방장도 아니면 지워진 후보를 되살릴 수 없다")
    @Test
    void rejectsRestoreByStranger() {
        // given
        RoomCandidate candidate = candidate(MEMBER_ID);
        candidate.remove(MEMBER_ID, OWNER_ID);

        // when & then
        assertThatThrownBy(() -> candidate.restore(STRANGER_ID, OWNER_ID, stay(), room(), LINK_URL, QUERY, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("되살릴 수 있습니다");
    }

    // 되살리기는 원상복구다. 소유권이 옮겨 가면 방장이 남의 카드를 되살린 뒤
    // 원래 올린 사람이 자기 카드를 못 지우는 상황이 생긴다
    @DisplayName("되살리면 가격은 갱신되고 등록자는 그대로다")
    @Test
    void refreshesValuesButKeepsRegistrantOnRestore() {
        // given
        RoomCandidate candidate = candidate(MEMBER_ID);
        candidate.remove(MEMBER_ID, OWNER_ID);
        ParsedRoom cheaper = room(180_000L);

        // when : 방장이 되살려도 등록자는 바뀌지 않는다
        candidate.restore(OWNER_ID, OWNER_ID, stay(cheaper), cheaper, LINK_URL, QUERY, null);

        // then
        assertThat(candidate.isDeleted()).isFalse();
        assertThat(candidate.getPrice().totalWon()).isEqualTo(180_000L);
        assertThat(candidate.getRegistrantId()).isEqualTo(MEMBER_ID);
    }

    // 지운 뒤에 그 방이 매진될 수도, 매진된 방을 지울 수도 있다.
    // 카드 위에 뜨는 문구는 하나뿐이라 어느 쪽이 이기는지 정해 두어야 한다
    @DisplayName("지워진 후보는 매진이어도 지워진 상태로 보인다")
    @Test
    void deletedWinsOverSoldOut() {
        // given
        RoomCandidate available = candidate(MEMBER_ID);
        RoomCandidate soldOut = soldOutCandidate(MEMBER_ID);
        RoomCandidate deletedAndSoldOut = soldOutCandidate(MEMBER_ID);
        deletedAndSoldOut.remove(MEMBER_ID, OWNER_ID);

        // when & then : 우리가 지운 사실이 플랫폼 재고보다 확실하다
        assertThat(available.availability()).isEqualTo(CandidateAvailability.AVAILABLE);
        assertThat(soldOut.availability()).isEqualTo(CandidateAvailability.SOLD_OUT);
        assertThat(deletedAndSoldOut.availability()).isEqualTo(CandidateAvailability.DELETED);
    }

    @DisplayName("등록자도 방장도 아니면 지울 수 없다")
    @Test
    void rejectsRemovalByStranger() {
        // given
        RoomCandidate candidate = candidate(MEMBER_ID);

        // when & then
        assertThatThrownBy(() -> candidate.remove(STRANGER_ID, OWNER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("올린 사람과 방장만");
    }

    // 남이 올린 카드가 방을 어지럽힐 때 방장이 정리할 수 있어야 한다
    @DisplayName("방장은 남이 올린 후보도 지울 수 있다")
    @Test
    void allowsRemovalByBoardOwner() {
        // given
        RoomCandidate candidate = candidate(MEMBER_ID);

        // when
        candidate.remove(OWNER_ID, OWNER_ID);

        // then
        assertThat(candidate.isDeleted()).isTrue();
    }

    @DisplayName("올린 사람은 자기 후보를 지울 수 있다")
    @Test
    void allowsRemovalByRegistrant() {
        // given
        RoomCandidate candidate = candidate(MEMBER_ID);

        // when
        candidate.remove(MEMBER_ID, OWNER_ID);

        // then
        assertThat(candidate.isDeleted()).isTrue();
    }

    // 카드의 가격은 그 시점 방 설정으로 읽은 값이라, 방 설정이 바뀌면 더는 맞지 않는다
    @DisplayName("등록할 때와 다른 조회 기준이면 예전 기준이다")
    @Test
    void detectsStaleAgainstChangedQuery() {
        // given
        RoomCandidate candidate = candidate(MEMBER_ID);

        // when & then
        assertThat(candidate.isStaleFor(QUERY)).isFalse();
        assertThat(candidate.isStaleFor(StayQuery.of(
                QUERY.checkIn(), QUERY.checkOut().plusDays(1), QUERY.guests()))).isTrue();
        assertThat(candidate.isStaleFor(StayQuery.of(
                QUERY.checkIn(), QUERY.checkOut(), QUERY.guests() + 2))).isTrue();
    }

    // 사이트는 읽혔는데 이 방만 목록에 없다. 일시적인 장애가 아니라
    // "바뀐 기준으로는 고를 수 없다"는 확인된 사실이라 매진과 같게 다룬다
    @DisplayName("사라진 방은 예약 마감이 되고 가격이 지워지며 기준이 지금으로 바뀐다")
    @Test
    void marksUnavailableForNewQuery() {
        // given
        RoomCandidate candidate = candidate(MEMBER_ID);
        StayQuery changed = StayQuery.of(LocalDate.of(2026, 10, 10), LocalDate.of(2026, 10, 12), 3);
        String newLink = "https://www.yeogi.com/domestic-accommodations/49688?checkIn=2026-10-10";

        // when
        candidate.markUnavailableFor(newLink, changed, null);

        // then : 카드는 회색으로 그려지고 목록 뒤로 밀린다
        assertThat(candidate.availability()).isEqualTo(CandidateAvailability.SOLD_OUT);

        // then : 예전 기준 가격이 남아 최신인 척하면 안 된다
        assertThat(candidate.getPrice()).isNull();

        // then : 기준을 지금으로 적어야 다음 요청에서 또 대상이 되지 않는다
        assertThat(candidate.isStaleFor(changed)).isFalse();
        assertThat(candidate.getLinkUrl()).isEqualTo(newLink);
    }

    // 파싱 실패는 예외로 걸러지지만 "그럴듯한 오답" 은 안 걸러진다.
    // 사이트가 마크업을 바꾸면 0원이나 자릿수가 어긋난 값이 그대로 카드에 박힌다
    @DisplayName("값이 미심쩍으면 그 값으로 덮지 않는다")
    @Test
    void rejectsImplausibleValues() {
        // given : 24만 2천원짜리 카드
        RoomCandidate candidate = candidate(MEMBER_ID);

        // when & then : 자릿수가 어긋난 값과 0원은 받지 않는다
        assertThat(candidate.accepts(plainRoom(3_000_000L))).isFalse();
        assertThat(candidate.accepts(plainRoom(0L))).isFalse();

        // then : 있을 법한 변동은 받는다 — 이것까지 막으면 기능이 아무 일도 하지 않는다
        assertThat(candidate.accepts(plainRoom(268_000L))).isTrue();
    }

    // 실패를 따로 저장하지 않는다. 성공한 카드만 시각이 올라가므로
    // 화면의 "3일 전 확인" 이 곧 "이 카드는 못 읽었다" 가 된다
    @DisplayName("값을 갈아끼운 카드만 확인 시각이 올라간다")
    @Test
    void stampsCheckedAtOnlyWhenRefreshed() {
        // given
        RoomCandidate candidate = candidate(MEMBER_ID);
        LocalDateTime checkedAt = LocalDateTime.of(2026, 9, 1, 14, 30);

        // then : 등록만 한 카드는 아직 다시 읽은 적이 없다
        assertThat(candidate.getCheckedAt()).isNull();

        // when
        ParsedRoom room = room(268_000L);
        candidate.refresh(stay(room), room, LINK_URL, QUERY, checkedAt);

        // then
        assertThat(candidate.getCheckedAt()).isEqualTo(checkedAt);
        assertThat(candidate.getPrice().totalWon()).isEqualTo(268_000L);
    }

    // 정가가 없는 방이다. room(long) 은 정가 55만원이 고정이라 총액을 그보다 올리면 만들 수 없다
    private ParsedRoom plainRoom(long totalWon) {
        return new ParsedRoom("752891", "스탠다드 더블",
                new RoomPrice(totalWon, null),
                new CheckInOut("15:00", LocalTime.of(15, 0), "11:00", LocalTime.of(11, 0)),
                new CancellationPolicy(true, "무료취소 - 9월 3일 23:59까지"),
                "7% 쿠폰 적용가", false, "https://img.example.com/room.jpg");
    }

    private RoomCandidate candidate(Long registrantId) {
        ParsedRoom room = room();

        return RoomCandidate.fromLink(BOARD_CODE,
                new AccommodationLink(Platform.YEOGI, "49688"), stay(room), room,
                LINK_URL, registrantId, QUERY);
    }

    private RoomCandidate soldOutCandidate(Long registrantId) {
        ParsedRoom room = soldOutRoom();

        return RoomCandidate.fromLink(BOARD_CODE,
                new AccommodationLink(Platform.YEOGI, "49688"), stay(room), room,
                LINK_URL, registrantId, QUERY);
    }

    private ParsedRoom room() {
        return room(242_000L);
    }

    private ParsedRoom soldOutRoom() {
        return new ParsedRoom("752891", "스탠다드 더블",
                new RoomPrice(242_000L, 550_000L),
                new CheckInOut("15:00", LocalTime.of(15, 0), "11:00", LocalTime.of(11, 0)),
                new CancellationPolicy(true, "무료취소 - 9월 3일 23:59까지"),
                "7% 쿠폰 적용가", true, "https://img.example.com/room.jpg");
    }

    private ParsedRoom room(long totalWon) {
        return new ParsedRoom("752891", "스탠다드 더블",
                new RoomPrice(totalWon, 550_000L),
                new CheckInOut("15:00", LocalTime.of(15, 0), "11:00", LocalTime.of(11, 0)),
                new CancellationPolicy(true, "무료취소 - 9월 3일 23:59까지"),
                "7% 쿠폰 적용가", false, "https://img.example.com/room.jpg");
    }

    private ParsedStay stay() {
        return stay(room());
    }

    private ParsedStay stay(ParsedRoom room) {
        return new ParsedStay("스카이베이호텔 경포", "강원 강릉시 강문동 258-4",
                "해변 도보 5분", 37.8038, 128.9082, "https://img.example.com/stay.jpg",
                List.of("수영장", "사우나"), List.of(room));
    }
}
