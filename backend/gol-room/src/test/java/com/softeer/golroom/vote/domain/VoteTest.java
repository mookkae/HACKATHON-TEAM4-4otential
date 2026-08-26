package com.softeer.golroom.vote.domain;

import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.InviteCode;
import com.softeer.golroom.board.domain.TravelPeriod;
import com.softeer.golroom.user.domain.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class VoteTest {

    private final Board board = Board.of(
            InviteCode.issue(), "제주여행",
            TravelPeriod.of(LocalDate.now(), LocalDate.now().plusDays(2)),
            4, User.of("김골룸"), LocalDate.now());

    @DisplayName("마감된 투표는 캐스팅할 수 없다")
    @Test
    void closedVoteIsNotCastable() {
        // given
        Vote vote = Vote.open(board);

        // when
        vote.close("share-code");

        // then
        assertThat(vote.isCastable()).isFalse();
    }

    @DisplayName("마감하면 공유 코드와 마감 시각이 부여된다")
    @Test
    void closeAssignsShareCode() {
        // given
        Vote vote = Vote.open(board);

        // when
        vote.close("share-code");

        // then
        assertThat(vote.getShareCode()).isEqualTo("share-code");
        assertThat(vote.getClosedAt()).isNotNull();
        assertThat(vote.getStatus()).isEqualTo(VoteStatus.CLOSED);
    }

    @DisplayName("열린 투표는 캐스팅할 수 있다")
    @Test
    void openVoteIsCastable() {
        // given & when
        Vote vote = Vote.open(board);

        // then
        assertThat(vote.isCastable()).isTrue();
    }
}
