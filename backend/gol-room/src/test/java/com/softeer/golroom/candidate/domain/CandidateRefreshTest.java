package com.softeer.golroom.candidate.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.softeer.golroom.candidate.exception.CandidateErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import java.time.Duration;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CandidateRefreshTest {

    private static final String BOARD_CODE = "ABCDEFGHJKLM";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 9, 1, 14, 30);
    private static final Duration ONE_HOUR = Duration.ofHours(1);

    // 방을 만들 때 기록을 미리 넣어 두지 않는다. 첫 새로고침은 언제나 통과해야 한다
    @DisplayName("한 번도 새로고침하지 않은 방은 언제나 가능하다")
    @Test
    void allowsFirstRefresh() {
        // given
        CandidateRefresh refresh = CandidateRefresh.neverRefreshedFor(BOARD_CODE);

        // when & then : 예외가 없고, 다음 가능 시각도 아직 없다
        refresh.ensureRefreshableAt(NOW, ONE_HOUR);
        assertThat(refresh.nextRefreshableAt(ONE_HOUR)).isEmpty();
    }

    // 골룸원 넷이 각자 눌러도 사이트는 한 번만 읽힌다 — 이 거절이 그 상한이다
    @DisplayName("쿨다운 안에 다시 누르면 거절한다")
    @Test
    void rejectsWithinCooldown() {
        // given : 방금 누군가 눌렀다
        CandidateRefresh refresh = CandidateRefresh.neverRefreshedFor(BOARD_CODE);
        refresh.refreshedBy("김골룸", NOW);

        // when & then
        assertThatThrownBy(() -> refresh.ensureRefreshableAt(NOW.plusMinutes(15), ONE_HOUR))
                .isInstanceOf(BusinessException.class)
                .hasMessage(CandidateErrorCode.REFRESH_COOLDOWN.message());
    }

    // 화면의 잠금 표시와 "누가 확인했는지" 문구가 이 둘로 그려진다
    @DisplayName("도장을 찍으면 다음 가능 시각과 누른 사람이 남는다")
    @Test
    void stampsActorAndNextTime() {
        // given
        CandidateRefresh refresh = CandidateRefresh.neverRefreshedFor(BOARD_CODE);

        // when
        refresh.refreshedBy("김골룸", NOW);

        // then
        assertThat(refresh.nextRefreshableAt(ONE_HOUR)).contains(NOW.plus(ONE_HOUR));
        assertThat(refresh.getRefreshedByNickname()).isEqualTo("김골룸");

        // then : 쿨다운이 지나면 다시 열린다
        refresh.ensureRefreshableAt(NOW.plus(ONE_HOUR), ONE_HOUR);
    }
}
