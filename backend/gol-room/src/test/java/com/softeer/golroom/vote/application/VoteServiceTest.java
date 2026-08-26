package com.softeer.golroom.vote.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.BoardMember;
import com.softeer.golroom.board.domain.BoardMemberRepository;
import com.softeer.golroom.board.domain.BoardRepository;
import com.softeer.golroom.board.domain.InviteCode;
import com.softeer.golroom.board.domain.TravelPeriod;
import com.softeer.golroom.board.exception.BoardErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.candidate.domain.RoomCandidate;
import com.softeer.golroom.candidate.domain.RoomCandidateRepository;
import com.softeer.golroom.support.CandidateFixture;
import com.softeer.golroom.support.IntegrationTestSupport;
import com.softeer.golroom.user.domain.User;
import com.softeer.golroom.user.domain.UserRepository;
import com.softeer.golroom.vote.application.dto.VoteResult;
import com.softeer.golroom.vote.domain.Vote;
import com.softeer.golroom.vote.domain.VoteCast;
import com.softeer.golroom.vote.domain.VoteCastRepository;
import com.softeer.golroom.vote.domain.VoteRepository;
import com.softeer.golroom.vote.domain.VoteStatus;
import com.softeer.golroom.vote.exception.VoteErrorCode;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DisplayName("VoteService 생성과 마감 통합 테스트")
class VoteServiceTest extends IntegrationTestSupport {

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

    @Autowired
    private VoteRepository voteRepository;

    @Autowired
    private VoteCastRepository voteCastRepository;

    @DisplayName("골룸장만 투표를 생성할 수 있다")
    @Test
    void onlyOwnerCanCreateVote() {
        // given
        User host = userRepository.save(User.of("방장"));
        User guest = userRepository.save(User.of("게스트"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, guest, "게스트"));
        candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156000L, host.getId()));

        // when & then
        assertThatThrownBy(() -> voteService.create(board.getCode(), guest.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessage(VoteErrorCode.NOT_HOST.message());
    }

    @DisplayName("활성 후보가 없으면 투표를 생성할 수 없다")
    @Test
    void cannotCreateWithoutActiveCandidates() {
        // given
        User host = userRepository.save(User.of("방장"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));

        // when & then
        assertThatThrownBy(() -> voteService.create(board.getCode(), host.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessage(VoteErrorCode.NO_CANDIDATES.message());
    }

    @DisplayName("이미 열린 투표가 있으면 새 투표를 열 수 없다")
    @Test
    void cannotOpenSecondVoteWhileOneIsOpen() {
        // given
        User host = userRepository.save(User.of("방장"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));
        candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156000L, host.getId()));
        voteService.create(board.getCode(), host.getId());

        // when & then
        assertThatThrownBy(() -> voteService.create(board.getCode(), host.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessage(VoteErrorCode.VOTE_ALREADY_OPEN.message());
    }

    @DisplayName("마감 후에는 같은 골룸방에서 재투표를 열 수 있다")
    @Test
    void canReVoteAfterClose() {
        // given
        User host = userRepository.save(User.of("방장"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));
        candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156000L, host.getId()));
        VoteResult opened = voteService.create(board.getCode(), host.getId());
        voteService.close(opened.voteId(), host.getId());

        // when
        VoteResult reopened = voteService.create(board.getCode(), host.getId());

        // then
        assertThat(reopened.voteId()).isNotEqualTo(opened.voteId());
        assertThat(reopened.status()).isEqualTo(VoteStatus.OPEN);
    }

    @DisplayName("스냅샷 version은 생성 이후 캐스팅·마감마다 증가한다")
    @Test
    void versionIncrementsOnCastAndClose() {
        // given
        User host = userRepository.save(User.of("방장"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));
        RoomCandidate candidate = candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156000L, host.getId()));
        VoteResult opened = voteService.create(board.getCode(), host.getId());

        // when
        VoteResult casted = voteService.cast(opened.voteId(), candidate.getId(), host.getId());
        VoteResult closed = voteService.close(opened.voteId(), host.getId());

        // then : 생성 시점 버전보다 캐스팅 후 버전이, 캐스팅 후 버전보다 마감 후 버전이 더 크다
        assertThat(casted.version()).isGreaterThan(opened.version());
        assertThat(closed.version()).isGreaterThan(casted.version());
    }

    @DisplayName("골룸장만 투표를 마감할 수 있다")
    @Test
    void onlyOwnerCanCloseVote() {
        // given
        User host = userRepository.save(User.of("방장"));
        User guest = userRepository.save(User.of("게스트"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));
        boardMemberRepository.save(BoardMember.of(board, guest, "게스트"));
        candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156000L, host.getId()));
        VoteResult opened = voteService.create(board.getCode(), host.getId());

        // when & then
        assertThatThrownBy(() -> voteService.close(opened.voteId(), guest.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessage(VoteErrorCode.NOT_HOST.message());
    }

    @DisplayName("마감하면 공유 코드가 발급되고, 참여자 수만큼 참여자 수가 잡힌다")
    @Test
    void closeAssignsShareCodeAndParticipantCount() {
        // given : 방장 외에 참여자 두 명이 더 있다
        User host = userRepository.save(User.of("방장"));
        User guest1 = userRepository.save(User.of("게스트1"));
        User guest2 = userRepository.save(User.of("게스트2"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));
        boardMemberRepository.save(BoardMember.of(board, guest1, "게스트1"));
        boardMemberRepository.save(BoardMember.of(board, guest2, "게스트2"));
        candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156000L, host.getId()));
        VoteResult opened = voteService.create(board.getCode(), host.getId());

        // when
        VoteResult closed = voteService.close(opened.voteId(), host.getId());

        // then : 아직 캐스팅이 없으므로 표는 전부 0표다
        assertThat(closed.status()).isEqualTo(VoteStatus.CLOSED);
        assertThat(closed.shareCode()).isNotBlank();
        assertThat(closed.closedAt()).isNotNull();
        assertThat(closed.participantCount()).isEqualTo(3);
        assertThat(closed.votedCount()).isEqualTo(0);
        assertThat(closed.candidates()).hasSize(1);
        assertThat(closed.candidates().get(0).voteCount()).isEqualTo(0);
        assertThat(closed.winners()).isEmpty();
    }

    @DisplayName("투표자는 전역 닉네임이 아니라 그 골룸방에서의 닉네임으로 표시된다")
    @Test
    void votersAreDisplayedWithBoardScopedNickname() {
        // given : 같은 사람이 이 방에서는 전역 닉네임과 다른 닉네임으로 참여했다
        User host = userRepository.save(User.of("방장"));
        User guest = userRepository.save(User.of("전역닉네임"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));
        boardMemberRepository.save(BoardMember.of(board, guest, "방닉네임"));
        RoomCandidate candidate = candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156000L, host.getId()));
        VoteResult opened = voteService.create(board.getCode(), host.getId());

        // and : 캐스팅 기능은 Task 4 대상이라 픽스처로 표를 직접 쌓아둔다
        Vote vote = voteRepository.findById(opened.voteId()).orElseThrow();
        voteCastRepository.save(VoteCast.of(vote, candidate.getId(), guest));

        // when
        VoteResult closed = voteService.close(opened.voteId(), host.getId());

        // then : 방 기준 닉네임이 보이고, 전역 닉네임은 노출되지 않는다
        assertThat(closed.candidates()).hasSize(1);
        assertThat(closed.candidates().get(0).voterNicknames()).containsExactly("방닉네임");
        assertThat(closed.candidates().get(0).voterNicknames()).doesNotContain("전역닉네임");
    }

    @DisplayName("참여자는 한 투표에서 여러 후보에 각각 투표할 수 있다")
    @Test
    void memberCanCastForMultipleCandidates() {
        // given
        User host = userRepository.save(User.of("방장"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));
        RoomCandidate candidateA = candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156000L, host.getId()));
        RoomCandidate candidateB = candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "2", "오션뷰", 184000L, host.getId()));
        VoteResult opened = voteService.create(board.getCode(), host.getId());

        // when
        voteService.cast(opened.voteId(), candidateA.getId(), host.getId());
        VoteResult result = voteService.cast(opened.voteId(), candidateB.getId(), host.getId());

        // then
        assertThat(result.candidates()).hasSize(2);
        assertThat(result.candidates()).allSatisfy(tally -> assertThat(tally.voteCount()).isEqualTo(1));
    }

    @DisplayName("같은 후보를 다시 누르면 투표가 취소된다")
    @Test
    void secondCastOnSameCandidateCancelsVote() {
        // given
        User host = userRepository.save(User.of("방장"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));
        RoomCandidate candidate = candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156000L, host.getId()));
        VoteResult opened = voteService.create(board.getCode(), host.getId());
        voteService.cast(opened.voteId(), candidate.getId(), host.getId());

        // when
        VoteResult result = voteService.cast(opened.voteId(), candidate.getId(), host.getId());

        // then
        assertThat(result.votedCount()).isZero();
        assertThat(result.candidates().get(0).voteCount()).isZero();
        assertThat(voteCastRepository.findByVote(
                        voteRepository.findById(opened.voteId()).orElseThrow()))
                .isEmpty();
    }

    @DisplayName("골룸방 참여자가 아니면 투표할 수 없다")
    @Test
    void nonMemberCannotCast() {
        // given
        User host = userRepository.save(User.of("방장"));
        User outsider = userRepository.save(User.of("외부인"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));
        RoomCandidate candidate = candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156000L, host.getId()));
        VoteResult opened = voteService.create(board.getCode(), host.getId());

        // when & then
        assertThatThrownBy(() -> voteService.cast(opened.voteId(), candidate.getId(), outsider.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessage(BoardErrorCode.NOT_A_MEMBER.message());
    }

    @DisplayName("득표율은 골룸방 참여자 수를 분모로 계산한다")
    @Test
    void percentageIsBasedOnBoardMemberCount() {
        // given : 참여자 5명 중 3명이 후보 A 에 투표
        User host = userRepository.save(User.of("방장"));
        User guest1 = userRepository.save(User.of("게스트1"));
        User guest2 = userRepository.save(User.of("게스트2"));
        User guest3 = userRepository.save(User.of("게스트3"));
        User guest4 = userRepository.save(User.of("게스트4"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));
        boardMemberRepository.save(BoardMember.of(board, guest1, "게스트1"));
        boardMemberRepository.save(BoardMember.of(board, guest2, "게스트2"));
        boardMemberRepository.save(BoardMember.of(board, guest3, "게스트3"));
        boardMemberRepository.save(BoardMember.of(board, guest4, "게스트4"));
        RoomCandidate candidate = candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156000L, host.getId()));
        VoteResult opened = voteService.create(board.getCode(), host.getId());

        // when
        voteService.cast(opened.voteId(), candidate.getId(), host.getId());
        voteService.cast(opened.voteId(), candidate.getId(), guest1.getId());
        VoteResult result = voteService.cast(opened.voteId(), candidate.getId(), guest2.getId());

        // then
        assertThat(result.participantCount()).isEqualTo(5);
        assertThat(result.votedCount()).isEqualTo(3);
        assertThat(result.candidates().get(0).percentage()).isEqualTo(60);
    }

    @DisplayName("동률인 후보는 마감 후 모두 공동 1위가 된다")
    @Test
    void tiedCandidatesAreBothWinnersAfterClose() {
        // given
        User host = userRepository.save(User.of("방장"));
        User guest = userRepository.save(User.of("게스트"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));
        boardMemberRepository.save(BoardMember.of(board, guest, "게스트"));
        RoomCandidate candidateA = candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156000L, host.getId()));
        RoomCandidate candidateB = candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "2", "오션뷰", 184000L, host.getId()));
        VoteResult opened = voteService.create(board.getCode(), host.getId());
        voteService.cast(opened.voteId(), candidateA.getId(), host.getId());
        voteService.cast(opened.voteId(), candidateB.getId(), guest.getId());

        // when
        VoteResult closed = voteService.close(opened.voteId(), host.getId());

        // then
        assertThat(closed.winners()).hasSize(2);
        assertThat(closed.winners())
                .extracting(tally -> tally.card().id())
                .containsExactlyInAnyOrder(candidateA.getId(), candidateB.getId());
    }

    @DisplayName("지워진 후보는 기존 표는 유지하지만 새 투표는 받지 않는다")
    @Test
    void deletedCandidateKeepsExistingVotesButRejectsNewOnes() {
        // given
        User host = userRepository.save(User.of("방장"));
        User guest = userRepository.save(User.of("게스트"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));
        boardMemberRepository.save(BoardMember.of(board, guest, "게스트"));
        RoomCandidate candidate = candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156000L, host.getId()));
        VoteResult opened = voteService.create(board.getCode(), host.getId());
        voteService.cast(opened.voteId(), candidate.getId(), host.getId());

        // when : 후보가 지워진다 (지우기 API 는 투표 중을 막으므로 도메인에서 직접 바꾼다)
        candidate.remove(host.getId(), board.getOwner().getId());
        candidateRepository.save(candidate);

        // then : 이미 쌓인 표는 결과에 남는다
        VoteResult result = voteService.getResult(opened.voteId(), host.getId());
        assertThat(result.candidates()).hasSize(1);
        assertThat(result.candidates().get(0).voteCount()).isEqualTo(1);

        // but : 새 캐스팅은 거부된다
        assertThatThrownBy(() -> voteService.cast(opened.voteId(), candidate.getId(), guest.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessage(VoteErrorCode.CANDIDATE_NOT_FOUND.message());
    }

    @DisplayName("매진된 후보만 있으면 투표를 시작할 수 없다")
    @Test
    void cannotCreateVoteWithOnlySoldOutCandidates() {
        // given
        User host = userRepository.save(User.of("방장"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));
        candidateRepository.save(
                CandidateFixture.soldOut(board.getCode(), "1", "라마다", 156_000L, host.getId()));

        // when & then
        assertThatThrownBy(() -> voteService.create(board.getCode(), host.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessage(VoteErrorCode.NO_CANDIDATES.message());
    }

    @DisplayName("진행 중인 투표에는 매진된 후보가 표시되거나 새 표를 받을 수 없다")
    @Test
    void soldOutCandidateIsExcludedFromOpenVote() {
        // given
        User host = userRepository.save(User.of("방장"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));
        RoomCandidate available = candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156_000L, host.getId()));
        RoomCandidate soldOut = candidateRepository.save(
                CandidateFixture.soldOut(board.getCode(), "2", "오션뷰", 184_000L, host.getId()));

        // when
        VoteResult opened = voteService.create(board.getCode(), host.getId());

        // then
        assertThat(opened.candidates()).extracting(tally -> tally.card().id())
                .containsExactly(available.getId());
        assertThatThrownBy(() -> voteService.cast(opened.voteId(), soldOut.getId(), host.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessage(VoteErrorCode.CANDIDATE_NOT_FOUND.message());
    }

    // 진행 중엔 후보 목록에서 빠져 표를 받지 못한 채로 마감되므로, 결과에 남으면 0표짜리 예약 불가 후보가 노출된다
    @DisplayName("마감된 투표 결과에도 매진 후보는 나오지 않는다")
    @Test
    void soldOutCandidateIsExcludedFromClosedResult() {
        // given
        User host = userRepository.save(User.of("방장"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));
        RoomCandidate available = candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156_000L, host.getId()));
        candidateRepository.save(
                CandidateFixture.soldOut(board.getCode(), "2", "오션뷰", 184_000L, host.getId()));
        VoteResult opened = voteService.create(board.getCode(), host.getId());
        voteService.cast(opened.voteId(), available.getId(), host.getId());

        // when
        VoteResult closed = voteService.close(opened.voteId(), host.getId());

        // then
        assertThat(closed.candidates()).extracting(tally -> tally.card().id())
                .containsExactly(available.getId());
        assertThat(closed.winners()).extracting(tally -> tally.card().id())
                .containsExactly(available.getId());
    }

    @DisplayName("마감된 투표에는 투표할 수 없다")
    @Test
    void cannotCastAfterClose() {
        // given
        User host = userRepository.save(User.of("방장"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));
        RoomCandidate candidate = candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156000L, host.getId()));
        VoteResult opened = voteService.create(board.getCode(), host.getId());
        voteService.close(opened.voteId(), host.getId());

        // when & then
        assertThatThrownBy(() -> voteService.cast(opened.voteId(), candidate.getId(), host.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessage(VoteErrorCode.VOTE_CLOSED.message());
    }

    @DisplayName("골룸방 참여자가 아니면 투표 결과를 조회할 수 없다")
    @Test
    void getResultRequiresMembership() {
        // given
        User host = userRepository.save(User.of("방장"));
        User outsider = userRepository.save(User.of("외부인"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));
        candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156000L, host.getId()));
        VoteResult opened = voteService.create(board.getCode(), host.getId());

        // when & then
        assertThatThrownBy(() -> voteService.getResult(opened.voteId(), outsider.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessage(BoardErrorCode.NOT_A_MEMBER.message());
    }

    private Board board(User owner) {
        return boardRepository.save(Board.of(
                InviteCode.issue(), "제주여행",
                TravelPeriod.of(LocalDate.now().plusDays(1), LocalDate.now().plusDays(3)),
                4, owner, LocalDate.now()));
    }
}
