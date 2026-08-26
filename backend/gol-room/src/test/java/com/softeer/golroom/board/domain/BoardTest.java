package com.softeer.golroom.board.domain;

import com.softeer.golroom.board.exception.BoardErrorCode;
import com.softeer.golroom.support.BoardFixture;
import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.user.domain.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BoardTest {

    private static final User OWNER = User.of("김골룸");
    private static final InviteCode CODE = InviteCode.issue();
    private static final TravelPeriod PERIOD =
            TravelPeriod.of(LocalDate.of(2026, 9, 10), LocalDate.of(2026, 9, 12));

    // 지난 날짜로 만든 방은 숙소 사이트가 막아둔 달력을 우회해 조회 URL 을 만들게 되고,
    // 사이트는 오류 대신 아무 값이나 돌려준다. 그 가격이 후보 카드에 진짜처럼 남는다
    @DisplayName("체크인이 오늘보다 앞서면 골룸방을 만들 수 없다")
    @Test
    void rejectsPastStartDate() {
        // given : 어제 체크인하는 일정
        LocalDate today = LocalDate.of(2026, 9, 10);
        TravelPeriod past = TravelPeriod.of(today.minusDays(1), today.plusDays(1));

        // when & then
        assertThatThrownBy(() -> Board.of(CODE, "경주 먹방팟", past, 4, OWNER, today))
                .isInstanceOf(BusinessException.class)
                .hasMessage(BoardErrorCode.PAST_START_DATE.message());
    }

    @DisplayName("오늘 체크인하는 골룸방은 만들 수 있다")
    @Test
    void acceptsTodayStartDate() {
        // given : 오늘 출발해서 내일 돌아오는 일정
        LocalDate today = LocalDate.of(2026, 9, 10);
        TravelPeriod fromToday = TravelPeriod.of(today, today.plusDays(1));

        // when
        Board board = Board.of(CODE, "경주 먹방팟", fromToday, 4, OWNER, today);

        // then
        assertThat(board.getPeriod().startDate()).isEqualTo(today);
    }

    // 끝난 방에 후보를 올리면 지난 날짜로 조회 URL 이 만들어지고, 숙소 사이트는
    // 오류 대신 아무 값이나 돌려준다. 카드에는 그 값이 진짜 가격처럼 남는다
    @DisplayName("여행이 끝난 방은 쓰기를 거절한다")
    @Test
    void rejectsWriteAfterTravelEnded() {
        // given : 9월 10일부터 12일까지 여행하는 방
        Board board = board();

        // when & then : 체크아웃 다음 날
        assertThatThrownBy(() -> board.ensureOngoingOn(LocalDate.of(2026, 9, 13)))
                .isInstanceOf(BusinessException.class)
                .hasMessage(BoardErrorCode.BOARD_ENDED.message());
    }

    @DisplayName("체크아웃 당일에는 아직 쓸 수 있다")
    @Test
    void allowsWriteOnCheckOutDay() {
        // given & when & then : 정산과 코멘트가 그날까지 오간다
        assertThatCode(() -> board().ensureOngoingOn(LocalDate.of(2026, 9, 12)))
                .doesNotThrowAnyException();
    }

    @DisplayName("결제수단을 바꾸면 앞서 고른 값은 남지 않는다")
    @Test
    void replacesPaymentMethods() {
        // given : 방장이 두 개를 정해둔 상태
        Board board = board();
        board.changePaymentMethods(new LinkedHashSet<>(
                Set.of(PaymentMethod.KAKAO_PAY, PaymentMethod.TOSS_PAY)));

        // when : 참여자가 하나만 남기고 다시 고른다
        board.changePaymentMethods(new LinkedHashSet<>(Set.of(PaymentMethod.KB_CARD)));

        // then : 화면이 보여준 체크 상태 그대로여야 하므로 이전 값은 사라진다
        assertThat(board.getPaymentMethods()).containsExactly(PaymentMethod.KB_CARD);
    }

    @DisplayName("결제수단은 처음에는 비어 있다")
    @Test
    void startsWithNoPaymentMethods() {
        // given & when & then : 건너뛸 수 있는 단계라 빈 값이 정상이다
        assertThat(board().getPaymentMethods()).isEmpty();
    }

    // 방을 만들 때 막은 것과 같은 이유로 수정도 막는다
    @DisplayName("지난 날짜로 시작하도록 일정을 바꿀 수 없다")
    @Test
    void rejectsPastStartDateOnChange() {
        // given
        LocalDate today = LocalDate.of(2026, 9, 1);
        Board board = board();

        // when & then
        assertThatThrownBy(() -> board.changeSettings(
                TravelPeriod.of(today.minusDays(1), today.plusDays(2)), 4, today, members(board, 1)))
                .isInstanceOf(BusinessException.class)
                .hasMessage(BoardErrorCode.PAST_START_DATE.message());
    }

    // 정원을 줄여 이미 들어온 사람을 밀어낼 수는 없다
    @DisplayName("이미 들어온 참여자 수보다 적은 정원으로 바꿀 수 없다")
    @Test
    void rejectsHeadcountBelowCurrentMembers() {
        // given : 세 명이 들어와 있는 방
        LocalDate today = LocalDate.of(2026, 9, 1);
        Board board = board();

        // when & then
        assertThatThrownBy(() -> board.changeSettings(
                TravelPeriod.of(today.plusDays(10), today.plusDays(12)), 2, today, members(board, 3)))
                .isInstanceOf(BusinessException.class)
                .hasMessage(BoardErrorCode.HEADCOUNT_BELOW_MEMBERS.message());
    }

    @DisplayName("일정과 인원을 함께 바꾼다")
    @Test
    void changesPeriodAndHeadcount() {
        // given
        LocalDate today = LocalDate.of(2026, 9, 1);
        Board board = board();

        // when
        board.changeSettings(
                TravelPeriod.of(today.plusDays(20), today.plusDays(23)), 6, today, members(board, 3));

        // then
        assertThat(board.getPeriod().startDate()).isEqualTo(today.plusDays(20));
        assertThat(board.nights()).isEqualTo(3);
        assertThat(board.getHeadcount()).isEqualTo(6);
    }

    @DisplayName("명단이 정원과 같으면 더 받지 않는다")
    @Test
    void rejectsJoinWhenFull() {
        // given : 정원 2 인 방에 둘이 들어와 있다
        User owner = BoardFixture.user(1L, "김골룸");
        Board board = BoardFixture.board(2, owner);
        BoardMembers members = BoardMembers.of(List.of(
                BoardFixture.member(board, owner),
                BoardFixture.member(board, BoardFixture.user(2L, "김동현"))));

        // when & then
        assertThatThrownBy(() -> board.ensureHasRoomFor(members))
                .isInstanceOf(BusinessException.class)
                .hasMessage(BoardErrorCode.HEADCOUNT_EXCEEDED.message());
    }

    @DisplayName("자리가 남아 있으면 통과한다")
    @Test
    void allowsJoinWhenNotFull() {
        // given
        User owner = BoardFixture.user(1L, "김골룸");
        Board board = BoardFixture.board(2, owner);
        BoardMembers members = BoardMembers.of(List.of(BoardFixture.member(board, owner)));

        // when & then
        assertThatNoException().isThrownBy(() -> board.ensureHasRoomFor(members));
    }

    private BoardMembers members(Board board, int count) {
        List<BoardMember> members = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            members.add(BoardFixture.member(board, BoardFixture.user(index + 1L, "참가자" + index)));
        }
        return BoardMembers.of(members);
    }

    private Board board() {
        return Board.of(CODE, "경주 먹방팟", PERIOD, 4, OWNER, LocalDate.of(2026, 9, 1));
    }
}