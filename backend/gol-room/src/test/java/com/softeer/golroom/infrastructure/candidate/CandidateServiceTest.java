package com.softeer.golroom.infrastructure.candidate;

import static org.assertj.core.api.Assertions.assertThat;

import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.BoardMember;
import com.softeer.golroom.board.domain.BoardMemberRepository;
import com.softeer.golroom.board.domain.BoardRepository;
import com.softeer.golroom.board.domain.InviteCode;
import com.softeer.golroom.board.domain.TravelPeriod;
import com.softeer.golroom.support.IntegrationTestSupport;
import com.softeer.golroom.user.domain.User;
import com.softeer.golroom.user.domain.UserRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

@RecordApplicationEvents
class CandidateServiceTest extends IntegrationTestSupport {

    @Autowired
    private CandidateService candidateService;

    @Autowired
    private CandidateRepository candidateRepository;

    @Autowired
    private BoardRepository boardRepository;

    @Autowired
    private BoardMemberRepository boardMemberRepository;

    @Autowired
    private UserRepository userRepository;

    @DisplayName("활성 후보만 조회하면 비활성 후보는 빠진다")
    @Test
    void returnsOnlyActiveCandidatesForActiveQuery() {
        // given
        Long boardId = 1L;
        Candidate active = candidateRepository.save(Candidate.of(boardId, "라마다", 156000, "https://a"));
        Candidate inactive = candidateRepository.save(Candidate.of(boardId, "오션뷰", 184000, "https://b"));
        inactive.deactivate();
        candidateRepository.save(inactive);

        // when
        List<CandidateInfo> result = candidateService.getActiveCandidates(boardId);

        // then
        assertThat(result).extracting(CandidateInfo::candidateId).containsExactly(active.getId());
    }

    @DisplayName("전체 후보 조회는 비활성 후보도 포함한다")
    @Test
    void allCandidatesIncludesInactiveOnes() {
        // given
        Long boardId = 2L;
        Candidate active = candidateRepository.save(Candidate.of(boardId, "라마다", 156000, "https://a"));
        Candidate inactive = candidateRepository.save(Candidate.of(boardId, "오션뷰", 184000, "https://b"));
        inactive.deactivate();
        candidateRepository.save(inactive);

        // when
        List<CandidateInfo> result = candidateService.getAllCandidates(boardId);

        // then
        assertThat(result)
                .extracting(CandidateInfo::candidateId)
                .containsExactlyInAnyOrder(active.getId(), inactive.getId());
    }

    @DisplayName("다른 골룸방의 후보는 조회되지 않는다")
    @Test
    void getCandidateReturnsEmptyForOtherBoard() {
        // given
        Long boardId = 3L;
        Long otherBoardId = 4L;
        Candidate candidate = candidateRepository.save(Candidate.of(boardId, "라마다", 156000, "https://a"));

        // when
        Optional<CandidateInfo> result = candidateService.getCandidate(otherBoardId, candidate.getId());

        // then
        assertThat(result).isEmpty();
    }

    @DisplayName("같은 골룸방의 후보는 정보로 조회된다")
    @Test
    void getCandidateReturnsInfoForSameBoard() {
        // given
        Long boardId = 5L;
        Candidate candidate = candidateRepository.save(Candidate.of(boardId, "라마다", 156000, "https://a"));

        // when
        Optional<CandidateInfo> result = candidateService.getCandidate(boardId, candidate.getId());

        // then
        assertThat(result).isPresent();
        assertThat(result.get().candidateId()).isEqualTo(candidate.getId());
        assertThat(result.get().boardId()).isEqualTo(boardId);
        assertThat(result.get().title()).isEqualTo("라마다");
        assertThat(result.get().price()).isEqualTo(156000);
        assertThat(result.get().originalUrl()).isEqualTo("https://a");
        assertThat(result.get().active()).isTrue();
    }

    @DisplayName("후보를 등록하면 저장되고 CandidateAdded 이벤트가 발행된다")
    @Test
    void createSavesCandidateAndPublishesCandidateAdded(ApplicationEvents events) {
        // given
        User owner = userRepository.save(User.of("방장"));
        Board board = boardRepository.save(Board.of(
                InviteCode.issue(), "제주여행",
                TravelPeriod.of(LocalDate.now().plusDays(1), LocalDate.now().plusDays(3)),
                4, owner, LocalDate.now()));
        boardMemberRepository.save(BoardMember.of(board, owner, "방장닉네임"));

        // when
        CandidateInfo result = candidateService.create(
                board.getId(), "라마다", 156000, "https://a", owner.getId());

        // then
        assertThat(result.boardId()).isEqualTo(board.getId());
        assertThat(result.title()).isEqualTo("라마다");
        assertThat(result.price()).isEqualTo(156000);
        assertThat(result.originalUrl()).isEqualTo("https://a");
        assertThat(result.active()).isTrue();

        assertThat(events.stream(CandidateAdded.class)).hasSize(1);
        CandidateAdded event = events.stream(CandidateAdded.class).findFirst().orElseThrow();
        assertThat(event.boardId()).isEqualTo(board.getId());
        assertThat(event.candidateId()).isEqualTo(result.candidateId());
        assertThat(event.actorId()).isEqualTo(owner.getId());
        assertThat(event.actorName()).isEqualTo("방장닉네임");
        assertThat(event.eventId()).isNotBlank();
        assertThat(event.occurredAt()).isNotNull();
    }
}
