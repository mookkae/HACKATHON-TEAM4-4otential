package com.softeer.golroom.candidate.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.softeer.golroom.common.exception.BusinessException;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ParsedStayTest {

    // 방 목록을 가진 쪽이 방을 찾는다. 서비스가 목록을 꺼내 뒤지면
    // "품절된 방은 고를 수 없다" 같은 규칙이 생겼을 때 뒤지는 자리마다 넣어야 한다
    @DisplayName("id 로 방을 골라낸다")
    @Test
    void findsRoomById() {
        // given
        ParsedStay stay = stay();

        // when
        ParsedRoom room = stay.roomOf("752892");

        // then
        assertThat(room.name()).isEqualTo("로얄 스위트");
    }

    // 미리보기 목록을 받아둔 뒤 다른 참여자가 그 방을 먼저 등록해 사라질 수 있다
    @DisplayName("없는 방을 고르면 거절한다")
    @Test
    void rejectsUnknownRoom() {
        // when & then
        assertThatThrownBy(() -> stay().roomOf("999999"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("선택한 방을 찾을 수 없습니다");
    }

    // 조회 기준이 바뀌면 플랫폼이 주는 방 목록 자체가 달라진다.
    // 실제로 9/25~9/27 은 24개, 10/10~10/12 는 23개였고 그 사이에서 한 방이 빠졌다
    @DisplayName("목록에 없는 방을 찾으면 비어 있다")
    @Test
    void findRoomIsEmptyWhenRoomGone() {
        // given
        ParsedStay stay = stay();

        // when & then
        assertThat(stay.findRoom("999999")).isEmpty();
        assertThat(stay.findRoom("752892")).isPresent();
    }

    private ParsedStay stay() {
        return new ParsedStay("스카이베이호텔 경포", "강원 강릉시", "해변 도보 5분",
                37.8, 128.9, "https://img/stay.jpg", List.of("수영장"),
                List.of(room("752891", "스탠다드 더블"), room("752892", "로얄 스위트")));
    }

    private ParsedRoom room(String id, String name) {
        return new ParsedRoom(id, name, new RoomPrice(242_000L, null),
                new CheckInOut("15:00", LocalTime.of(15, 0), "11:00", LocalTime.of(11, 0)),
                new CancellationPolicy(true, null), null, false, null);
    }
}
