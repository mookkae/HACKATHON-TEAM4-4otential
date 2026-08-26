package com.softeer.golroom.support;

import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.BoardMember;
import com.softeer.golroom.board.domain.InviteCode;
import com.softeer.golroom.board.domain.TravelPeriod;
import com.softeer.golroom.user.domain.User;
import java.time.LocalDate;
import org.springframework.test.util.ReflectionTestUtils;

// 명단 판정은 사용자 id 비교인데 저장 전 엔티티의 id 는 null 이다.
// 운영 코드에 setter 를 여는 대신 테스트 쪽에서만 넣는다
public final class BoardFixture {

    private static final LocalDate START = LocalDate.of(2026, 9, 11);

    private BoardFixture() {
    }

    public static User user(long id, String nickname) {
        User user = User.of(nickname);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    public static Board board(int headcount, User owner) {
        return Board.of(InviteCode.issue(), "경주 먹방팟",
                TravelPeriod.of(START, START.plusDays(2)), headcount, owner, START.minusDays(30));
    }

    public static BoardMember member(Board board, User user) {
        return BoardMember.of(board, user, user.getNickname());
    }
}
