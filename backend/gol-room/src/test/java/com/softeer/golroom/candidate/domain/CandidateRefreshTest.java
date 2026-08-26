package com.softeer.golroom.candidate.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.softeer.golroom.candidate.exception.CandidateErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CandidateRefreshTest {

    private static final String BOARD_CODE = "ABCDEFGHJKLM";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 9, 1, 14, 30);
    private static final Duration ONE_HOUR = Duration.ofHours(1);
    private static final StayQuery SEPTEMBER =
            StayQuery.of(LocalDate.of(2026, 9, 20), LocalDate.of(2026, 9, 23), 4);
    private static final StayQuery OCTOBER =
            StayQuery.of(LocalDate.of(2026, 10, 10), LocalDate.of(2026, 10, 13), 4);

    // 방을 만들 때 기록을 미리 넣어 두지 않는다. 첫 새로고침은 언제나 통과해야 한다
    @DisplayName("한 번도 새로고침하지 않은 방은 언제나 가능하다")
    @Test
    void allowsFirstRefresh() {
        // given
        CandidateRefresh refresh = CandidateRefresh.neverRefreshedFor(BOARD_CODE);

        // when & then : 예외가 없고, 다음 가능 시각도 아직 없다
        refresh.ensureRefreshableAt(NOW, ONE_HOUR, SEPTEMBER);
        assertThat(refresh.nextRefreshableAt(ONE_HOUR, SEPTEMBER)).isEmpty();
    }

    // 골룸원 넷이 각자 눌러도 사이트는 한 번만 읽힌다 — 이 거절이 그 상한이다
    @DisplayName("쿨다운 안에 다시 누르면 거절한다")
    @Test
    void rejectsWithinCooldown() {
        // given : 방금 누군가 눌렀다
        CandidateRefresh refresh = CandidateRefresh.neverRefreshedFor(BOARD_CODE);
        refresh.refreshedBy("김골룸", NOW, SEPTEMBER);

        // when & then
        assertThatThrownBy(() -> refresh.ensureRefreshableAt(NOW.plusMinutes(15), ONE_HOUR, SEPTEMBER))
                .isInstanceOf(BusinessException.class)
                .hasMessage(CandidateErrorCode.REFRESH_COOLDOWN.message());
    }

    // 대기 시간이 이것을 막으면 화면이 고치라고 말하면서 눌러도 거절한다
    @DisplayName("조회 조건이 바뀌면 대기 시간 안이어도 통과한다")
    @Test
    void allowsWhenQueryChanged() {
        // given : 9월 기준으로 방금 읽었다
        CandidateRefresh refresh = CandidateRefresh.neverRefreshedFor(BOARD_CODE);
        refresh.refreshedBy("김골룸", NOW, SEPTEMBER);

        // when & then : 일정이 10월로 바뀌면 곧바로 통과한다
        refresh.ensureRefreshableAt(NOW.plusMinutes(1), ONE_HOUR, OCTOBER);
    }

    // 면제 상태인데 시각을 내려보내면 서버는 허용하는데 눌리지 않는 버튼이 된다
    @DisplayName("조건이 바뀌면 다음 가능 시각이 비어 있다")
    @Test
    void hasNoNextTimeWhenQueryChanged() {
        // given
        CandidateRefresh refresh = CandidateRefresh.neverRefreshedFor(BOARD_CODE);
        refresh.refreshedBy("김골룸", NOW, SEPTEMBER);

        // when & then
        assertThat(refresh.nextRefreshableAt(ONE_HOUR, OCTOBER)).isEmpty();
        assertThat(refresh.nextRefreshableAt(ONE_HOUR, SEPTEMBER)).contains(NOW.plus(ONE_HOUR));
    }

    // 면제가 반복되면 대기 시간이 무력화된다. 도장에 새 조건이 남아야 한 번으로 끝난다
    @DisplayName("바뀐 조건으로 한 번 읽으면 그 조건에는 다시 대기 시간이 걸린다")
    @Test
    void reappliesCooldownAfterQueryChanged() {
        // given : 9월로 읽은 뒤 10월로 바뀌어 다시 읽었다
        CandidateRefresh refresh = CandidateRefresh.neverRefreshedFor(BOARD_CODE);
        refresh.refreshedBy("김골룸", NOW, SEPTEMBER);
        refresh.refreshedBy("최화진", NOW.plusMinutes(1), OCTOBER);

        // when & then
        assertThatThrownBy(() ->
                refresh.ensureRefreshableAt(NOW.plusMinutes(2), ONE_HOUR, OCTOBER))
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
        refresh.refreshedBy("김골룸", NOW, SEPTEMBER);

        // then
        assertThat(refresh.nextRefreshableAt(ONE_HOUR, SEPTEMBER)).contains(NOW.plus(ONE_HOUR));
        assertThat(refresh.getRefreshedByNickname()).isEqualTo("김골룸");

        // then : 쿨다운이 지나면 다시 열린다
        refresh.ensureRefreshableAt(NOW.plus(ONE_HOUR), ONE_HOUR, SEPTEMBER);
    }
}
