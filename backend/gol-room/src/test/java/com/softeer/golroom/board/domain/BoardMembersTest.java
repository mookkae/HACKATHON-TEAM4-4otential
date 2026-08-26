package com.softeer.golroom.board.domain;

import com.softeer.golroom.board.exception.BoardErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.support.BoardFixture;
import com.softeer.golroom.user.domain.User;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("골룸방 참여자 명단")
class BoardMembersTest {

    @DisplayName("이미 참여한 사람을 명단에서 찾는다")
    @Test
    void findsJoinedUser() {
        // given
        User owner = BoardFixture.user(1L, "김골룸");
        User joined = BoardFixture.user(2L, "김동현");
        Board board = BoardFixture.board(4, owner);
        BoardMembers members = BoardMembers.of(List.of(
                BoardFixture.member(board, owner), BoardFixture.member(board, joined)));

        // when & then
        assertThat(members.findBy(joined)).isPresent();
    }

    // 같은 사람인지는 id 로 판정한다. 객체 동일성으로 비교하면 지연 프록시가 끼는 순간
    // 조용히 못 찾고 중복 참여로 넘어간다
    @DisplayName("참여하지 않은 사람은 명단에서 찾지 못한다")
    @Test
    void doesNotFindStranger() {
        // given
        User owner = BoardFixture.user(1L, "김골룸");
        User stranger = BoardFixture.user(9L, "최화진");
        Board board = BoardFixture.board(4, owner);
        BoardMembers members = BoardMembers.of(List.of(BoardFixture.member(board, owner)));

        // when & then
        assertThat(members.findBy(stranger)).isEmpty();
    }

    // 후보 카드에 등록자 닉네임만 뜨므로 같은 닉네임이 둘이면 누가 올렸는지 구분되지 않는다
    @DisplayName("명단에 이미 있는 닉네임은 쓸 수 없다")
    @Test
    void rejectsTakenNickname() {
        // given
        User owner = BoardFixture.user(1L, "김골룸");
        Board board = BoardFixture.board(4, owner);
        BoardMembers members = BoardMembers.of(List.of(BoardFixture.member(board, owner)));

        // when & then
        assertThatThrownBy(() -> members.ensureNicknameFree("김골룸"))
                .isInstanceOf(BusinessException.class)
                .hasMessage(BoardErrorCode.DUPLICATE_NICKNAME.message());
    }

    @DisplayName("명단에 없는 닉네임은 그대로 통과한다")
    @Test
    void allowsFreeNickname() {
        // given
        User owner = BoardFixture.user(1L, "김골룸");
        Board board = BoardFixture.board(4, owner);
        BoardMembers members = BoardMembers.of(List.of(BoardFixture.member(board, owner)));

        // when & then
        assertThatNoException().isThrownBy(() -> members.ensureNicknameFree("김동현"));
    }

    // 참여 응답에 새 참여자가 들어가야 하는데, 방금 저장한 것을 다시 조회할 이유가 없다.
    // 원본을 그 자리에서 고치면 이 타입이 불변이라는 근거가 사라진다
    @DisplayName("참여자를 더한 명단은 원본 명단을 바꾸지 않는다")
    @Test
    void plusKeepsOriginalIntact() {
        // given
        User owner = BoardFixture.user(1L, "김골룸");
        User newcomer = BoardFixture.user(2L, "김동현");
        Board board = BoardFixture.board(4, owner);
        BoardMembers members = BoardMembers.of(List.of(BoardFixture.member(board, owner)));

        // when
        BoardMembers added = members.plus(BoardFixture.member(board, newcomer));

        // then
        assertThat(added.size()).isEqualTo(2);
        assertThat(members.size()).isEqualTo(1);
    }
}
