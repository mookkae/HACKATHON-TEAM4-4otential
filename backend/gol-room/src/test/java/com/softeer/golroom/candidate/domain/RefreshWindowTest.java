package com.softeer.golroom.candidate.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RefreshWindowTest {

    private static final LocalDateTime REFRESHED_AT = LocalDateTime.of(2026, 9, 1, 14, 30);
    private static final Duration ONE_HOUR = Duration.ofHours(1);

    // 방 사람 넷이 각자 눌러도 숙소 사이트를 네 번 읽지 않게 하는 것이 이 판정의 목적이다
    @DisplayName("쿨다운이 지나지 않으면 창이 닫혀 있다")
    @Test
    void staysClosedBeforeCooldownPasses() {
        // given
        RefreshWindow window = new RefreshWindow(REFRESHED_AT, ONE_HOUR);

        // when & then
        assertThat(window.isOpenAt(REFRESHED_AT.plusMinutes(59).plusSeconds(59))).isFalse();
    }

    // then : 정확히 쿨다운만큼 지난 순간은 열림으로 본다.
    // 닫힘으로 두면 "1시간 뒤 가능" 이라 적어 놓고 그 시각에 눌러도 거절당한다
    @DisplayName("쿨다운이 지난 순간부터 창이 열린다")
    @Test
    void opensExactlyWhenCooldownPasses() {
        // given
        RefreshWindow window = new RefreshWindow(REFRESHED_AT, ONE_HOUR);

        // when & then
        assertThat(window.isOpenAt(REFRESHED_AT.plus(ONE_HOUR))).isTrue();
        assertThat(window.nextOpenAt()).isEqualTo(REFRESHED_AT.plus(ONE_HOUR));
    }
}
