package com.softeer.golroom.board.domain;

import com.softeer.golroom.board.exception.BoardErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.user.domain.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BoardTest {

    private static final User OWNER = User.of("김골룸");
    private static final InviteCode CODE = InviteCode.issue();

    // 숙소 조회 URL 이 이 값으로 만들어진다. 박 수가 틀리면 모든 후보의 가격이 틀린다
    @DisplayName("여행 일정에서 숙박 일수를 센다")
    @ParameterizedTest(name = "{0} 부터 {1} 까지면 {2}박")
    @CsvSource({
            // 하루만 묵는 가장 흔한 경우
            "2026-09-10, 2026-09-11, 1",
            // 주말 2박
            "2026-09-10, 2026-09-12, 2",
            // 달을 넘어가도 날짜 차이로 센다
            "2026-09-29, 2026-10-02, 3"
    })
    void countsNights(LocalDate startDate, LocalDate endDate, int expected) {
        // given & when
        Board board = Board.of(CODE, "경주 먹방팟", startDate, endDate, 4, OWNER);

        // then
        assertThat(board.nights()).isEqualTo(expected);
    }

    // 체크아웃이 체크인보다 이르면 야놀자 조회가 빈 결과로 돌아와 원인을 찾기 어려워진다
    @DisplayName("체크아웃이 체크인보다 늦지 않으면 만들 수 없다")
    @ParameterizedTest(name = "{0} 부터 {1} 까지")
    @CsvSource({
            // 같은 날은 숙박이 아니다
            "2026-09-10, 2026-09-10",
            // 뒤집힌 입력
            "2026-09-12, 2026-09-10"
    })
    void rejectsInvalidPeriod(LocalDate startDate, LocalDate endDate) {
        // when & then
        assertThatThrownBy(() -> Board.of(CODE, "경주 먹방팟", startDate, endDate, 4, OWNER))
                .isInstanceOf(BusinessException.class)
                .hasMessage(BoardErrorCode.INVALID_PERIOD.message());
    }

    @DisplayName("결제수단을 바꾸면 앞서 고른 값은 남지 않는다")
    @Test
    void replacesPaymentMethods() {
        // given : 방장이 두 개를 정해둔 상태
        Board board = board();
        board.changePaymentMethods(new LinkedHashSet<>(
                Set.of(PaymentMethod.KAKAO_PAY, PaymentMethod.TOSS_PAY)));

        // when : 참여자가 하나만 남기고 다시 고른다
        board.changePaymentMethods(new LinkedHashSet<>(Set.of(PaymentMethod.NOL_MONEY)));

        // then : 화면이 보여준 체크 상태 그대로여야 하므로 이전 값은 사라진다
        assertThat(board.getPaymentMethods()).containsExactly(PaymentMethod.NOL_MONEY);
    }

    @DisplayName("결제수단은 처음에는 비어 있다")
    @Test
    void startsWithNoPaymentMethods() {
        // given & when & then : 건너뛸 수 있는 단계라 빈 값이 정상이다
        assertThat(board().getPaymentMethods()).isEmpty();
    }

    private Board board() {
        return Board.of(CODE, "경주 먹방팟",
                LocalDate.of(2026, 9, 10), LocalDate.of(2026, 9, 12), 4, OWNER);
    }
}
