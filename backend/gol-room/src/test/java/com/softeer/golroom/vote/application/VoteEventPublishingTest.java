package com.softeer.golroom.vote.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.BoardMember;
import com.softeer.golroom.board.domain.BoardMemberRepository;
import com.softeer.golroom.board.domain.BoardRepository;
import com.softeer.golroom.board.domain.InviteCode;
import com.softeer.golroom.board.domain.TravelPeriod;
import com.softeer.golroom.candidate.domain.RoomCandidateRepository;
import com.softeer.golroom.support.CandidateFixture;
import com.softeer.golroom.support.IntegrationTestSupport;
import com.softeer.golroom.user.domain.User;
import com.softeer.golroom.user.domain.UserRepository;
import com.softeer.golroom.vote.application.dto.VoteResult;
import com.softeer.golroom.vote.domain.event.VoteEnded;
import com.softeer.golroom.vote.domain.event.VoteStarted;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

@DisplayName("VoteService 이벤트 발행 테스트")
@RecordApplicationEvents
class VoteEventPublishingTest extends IntegrationTestSupport {

    @Autowired
    private VoteService voteService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BoardRepository boardRepository;

    @Autowired
    private BoardMemberRepository boardMemberRepository;

    @Autowired
    private RoomCandidateRepository candidateRepository;

    @DisplayName("투표를 생성하면 VoteStarted 이벤트가 발행된다")
    @Test
    void createPublishesVoteStartedAfterCommit(ApplicationEvents events) {
        // given
        User host = userRepository.save(User.of("방장"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방닉네임"));
        candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156000L, host.getId()));

        // when
        VoteResult opened = voteService.create(board.getCode(), host.getId());

        // then
        assertThat(events.stream(VoteStarted.class)).hasSize(1);
        VoteStarted event = events.stream(VoteStarted.class).findFirst().orElseThrow();
        assertThat(event.roomId()).isEqualTo(board.getId());
        assertThat(event.voteId()).isEqualTo(opened.voteId());
        assertThat(event.actorId()).isEqualTo(host.getId());
        assertThat(event.actorName()).isEqualTo("방닉네임");
        assertThat(event.eventId()).isNotBlank();
        assertThat(event.occurredAt()).isNotNull();
    }

    @DisplayName("투표를 마감하면 VoteEnded 이벤트가 방장 정보와 함께 발행된다")
    @Test
    void closePublishesVoteEndedWithActor(ApplicationEvents events) {
        // given
        User host = userRepository.save(User.of("방장"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방닉네임"));
        candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156000L, host.getId()));
        VoteResult opened = voteService.create(board.getCode(), host.getId());

        // when
        voteService.close(opened.voteId(), host.getId());

        // then
        assertThat(events.stream(VoteEnded.class)).hasSize(1);
        VoteEnded event = events.stream(VoteEnded.class).findFirst().orElseThrow();
        assertThat(event.roomId()).isEqualTo(board.getId());
        assertThat(event.voteId()).isEqualTo(opened.voteId());
        assertThat(event.actorId()).isEqualTo(host.getId());
        assertThat(event.actorName()).isEqualTo("방닉네임");
        assertThat(event.eventId()).isNotBlank();
        assertThat(event.occurredAt()).isNotNull();
    }

    private Board board(User owner) {
        return boardRepository.save(Board.of(
                InviteCode.issue(), "제주여행",
                TravelPeriod.of(LocalDate.now().plusDays(1), LocalDate.now().plusDays(3)),
                4, owner, LocalDate.now()));
    }
}
