package com.softeer.golroom.board.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.BoardMember;
import com.softeer.golroom.board.domain.BoardMemberRepository;
import com.softeer.golroom.board.domain.BoardRepository;
import com.softeer.golroom.board.domain.InviteCode;
import com.softeer.golroom.board.domain.TravelPeriod;
import com.softeer.golroom.board.domain.event.MemberJoined;
import com.softeer.golroom.support.IntegrationTestSupport;
import com.softeer.golroom.user.domain.User;
import com.softeer.golroom.user.domain.UserRepository;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

@DisplayName("BoardService 이벤트 발행 테스트")
@RecordApplicationEvents
class BoardEventPublishingTest extends IntegrationTestSupport {

    @Autowired
    private BoardService boardService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BoardRepository boardRepository;

    @Autowired
    private BoardMemberRepository boardMemberRepository;

    @DisplayName("새 참여자가 join 하면 MemberJoined 이벤트가 발행된다")
    @Test
    void joinPublishesMemberJoinedForNewMember(ApplicationEvents events) {
        // given
        User owner = userRepository.save(User.of("방장"));
        Board board = board(owner);
        boardMemberRepository.save(BoardMember.of(board, owner, "방장닉네임"));
        User newMember = userRepository.save(User.of("새참여자"));

        // when
        boardService.join(board.getCode(), newMember.getToken(), "닉네임");

        // then
        assertThat(events.stream(MemberJoined.class)).hasSize(1);
        MemberJoined event = events.stream(MemberJoined.class).findFirst().orElseThrow();
        assertThat(event.boardId()).isEqualTo(board.getId());
        assertThat(event.actorId()).isEqualTo(newMember.getId());
        assertThat(event.actorName()).isEqualTo("닉네임");
        assertThat(event.eventId()).isNotBlank();
        assertThat(event.occurredAt()).isNotNull();
    }

    @DisplayName("이미 참여한 사람이 닉네임만 바꾸며 다시 join 하면 이벤트가 발행되지 않는다")
    @Test
    void rejoinDoesNotPublishMemberJoined(ApplicationEvents events) {
        // given
        User owner = userRepository.save(User.of("방장"));
        Board board = board(owner);
        boardMemberRepository.save(BoardMember.of(board, owner, "방장닉네임"));
        User member = userRepository.save(User.of("참여자"));
        boardService.join(board.getCode(), member.getToken(), "원래닉네임");

        // when
        boardService.join(board.getCode(), member.getToken(), "바뀐닉네임");

        // then
        // 최초 join(신규 저장) 때 발행된 1건만 있고, 재참여(rename)로는 추가 발행이 없다
        assertThat(events.stream(MemberJoined.class)).hasSize(1);
    }

    private Board board(User owner) {
        return boardRepository.save(Board.of(
                InviteCode.issue(), "제주여행",
                TravelPeriod.of(LocalDate.now().plusDays(1), LocalDate.now().plusDays(3)),
                4, owner, LocalDate.now()));
    }
}
