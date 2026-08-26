package com.softeer.golroom.vote.application;

import com.softeer.golroom.board.application.BoardService;
import com.softeer.golroom.board.application.dto.BoardInfo;
import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.BoardRepository;
import com.softeer.golroom.board.exception.BoardErrorCode;
import com.softeer.golroom.candidate.application.CandidateQueryService;
import com.softeer.golroom.candidate.application.dto.CandidateInfo;
import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.user.application.UserService;
import com.softeer.golroom.user.domain.User;
import com.softeer.golroom.vote.application.dto.CandidateTally;
import com.softeer.golroom.vote.application.dto.ShareResult;
import com.softeer.golroom.vote.application.dto.VoteResult;
import com.softeer.golroom.vote.domain.Vote;
import com.softeer.golroom.vote.domain.VoteCast;
import com.softeer.golroom.vote.domain.VoteCastRepository;
import com.softeer.golroom.vote.domain.VoteRepository;
import com.softeer.golroom.vote.domain.VoteStatus;
import com.softeer.golroom.vote.domain.event.VoteEnded;
import com.softeer.golroom.vote.domain.event.VoteSnapshotChanged;
import com.softeer.golroom.vote.domain.event.VoteStarted;
import com.softeer.golroom.vote.exception.VoteErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VoteService {

    private final VoteRepository voteRepository;
    private final VoteCastRepository voteCastRepository;
    // Vote 가 Board 를 연관관계로 들고 있어 엔티티가 필요하다. 참여자 판정은 BoardService 가 한다
    private final BoardRepository boardRepository;
    private final BoardService boardService;
    private final CandidateQueryService candidateQueryService;
    private final UserService userService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public VoteResult create(String boardCode, Long userId) {
        BoardInfo info = boardService.findAsMember(boardCode, userId);
        ensureHost(info, userId);

        Board board = findBoard(boardCode);
        if (voteRepository.existsByBoardAndStatus(board, VoteStatus.OPEN)) {
            throw new BusinessException(VoteErrorCode.VOTE_ALREADY_OPEN);
        }
        if (!candidateQueryService.hasVotableCandidate(boardCode)) {
            throw new BusinessException(VoteErrorCode.NO_CANDIDATES);
        }

        Vote vote = voteRepository.save(Vote.open(board));
        // 방 단위 SSE 구독자는 투표 시작도 다른 변경과 같은 스냅샷 신호로 받는다.
        // 재투표 직전의 마감 상태를 조회 중이던 클라이언트도 새 OPEN 상태를 다시 읽게 한다.
        eventPublisher.publishEvent(new VoteSnapshotChanged(vote.getId()));
        eventPublisher.publishEvent(new VoteStarted(
                UUID.randomUUID().toString(), board.getId(), vote.getId(),
                info.ownerId(), info.nicknameOf(info.ownerId()), LocalDateTime.now()));
        return toResult(vote, info);
    }

    @Transactional
    public VoteResult close(Long voteId, Long userId) {
        Vote vote = findVote(voteId);
        Board board = vote.getBoard();
        BoardInfo info = boardService.findAsMember(board.getCode(), userId);

        ensureHost(info, userId);

        if (!vote.isCastable()) {
            throw new BusinessException(VoteErrorCode.VOTE_CLOSED);
        }

        vote.close(UUID.randomUUID().toString());
        vote.bumpVersion();
        eventPublisher.publishEvent(new VoteSnapshotChanged(vote.getId()));
        eventPublisher.publishEvent(new VoteEnded(
                UUID.randomUUID().toString(), board.getId(), vote.getId(),
                info.ownerId(), info.nicknameOf(info.ownerId()), LocalDateTime.now()));
        return toResult(vote, info);
    }

    @Transactional
    public VoteResult cast(Long voteId, Long candidateId, Long userId) {
        // 같은 후보를 겹쳐 누르면 존재 확인과 삽입/삭제가 원자적이지 않아 서로 충돌한다.
        // 투표 행을 잠가 같은 투표에 대한 캐스팅을 직렬화한다
        Vote vote = voteRepository.findByIdForUpdate(voteId)
                .orElseThrow(() -> new BusinessException(VoteErrorCode.VOTE_NOT_FOUND));
        Board board = vote.getBoard();
        BoardInfo info = boardService.findAsMember(board.getCode(), userId);
        User voter = userService.getById(userId);

        if (!vote.isCastable()) {
            throw new BusinessException(VoteErrorCode.VOTE_CLOSED);
        }

        // 지워졌거나 매진된 후보는 오래 열어 둔 화면에서 표가 날아와도 받지 않는다.
        CandidateInfo candidate = candidateQueryService.findVotable(info, candidateId)
                .orElseThrow(() -> new BusinessException(VoteErrorCode.CANDIDATE_NOT_FOUND));

        // 후보별로 독립 투표한다. 같은 후보를 다시 누르면 해당 표만 취소된다.
        voteCastRepository.findByVoteAndCandidateIdAndVoter(vote, candidate.id(), voter)
                .ifPresentOrElse(voteCastRepository::delete,
                        () -> voteCastRepository.save(VoteCast.of(vote, candidate.id(), voter)));
        vote.bumpVersion();

        eventPublisher.publishEvent(new VoteSnapshotChanged(vote.getId()));
        return toResult(vote, info);
    }

    // 참여자가 새로고침해도 투표를 다시 찾을 수 있도록, 진행 중이든 마감됐든 이 방의 가장 최근 투표를 돌려준다.
    // 아직 한 번도 투표가 열리지 않았으면 VOTE_NOT_FOUND 로, 화면은 이를 "아직 시작 안 됨"으로 다룬다.
    public VoteResult getLatestForBoard(String boardCode, Long requesterUserId) {
        BoardInfo board = boardService.findAsMember(boardCode, requesterUserId);

        Vote vote = voteRepository.findFirstByBoardOrderByIdDesc(findBoard(boardCode))
                .orElseThrow(() -> new BusinessException(VoteErrorCode.VOTE_NOT_FOUND));
        return toResult(vote, board);
    }

    public VoteResult getResult(Long voteId, Long requesterUserId) {
        Vote vote = findVote(voteId);

        return toResult(vote, boardService.findAsMember(vote.getBoard().getCode(), requesterUserId));
    }

    // 멤버십 검증 없이 스냅샷만 만든다. SSE 브로드캐스트는 구독 시점에 이미 멤버십을 확인한
    // 클라이언트에게 서버 내부에서 보내는 것이므로 여기서 다시 확인할 필요가 없다.
    public VoteResult getSnapshot(Long voteId) {
        Vote vote = findVote(voteId);

        return toResult(vote, boardService.find(vote.getBoard().getCode()));
    }

    // 공유 코드 조회는 비로그인 접근이라 멤버십 검증을 하지 않는다
    public ShareResult getResultByShareCode(String shareCode) {
        Vote vote = voteRepository.findByShareCode(shareCode)
                .orElseThrow(() -> new BusinessException(VoteErrorCode.VOTE_NOT_FOUND));

        VoteResult result = toResult(vote, boardService.find(vote.getBoard().getCode()));
        return new ShareResult(result.voteId(), result.boardId(), result.closedAt(), result.winners());
    }

    private Board findBoard(String boardCode) {
        return boardRepository.findByCode(boardCode)
                .orElseThrow(() -> new BusinessException(BoardErrorCode.BOARD_NOT_FOUND));
    }

    private Vote findVote(Long voteId) {
        return voteRepository.findById(voteId)
                .orElseThrow(() -> new BusinessException(VoteErrorCode.VOTE_NOT_FOUND));
    }

    private void ensureHost(BoardInfo board, Long requesterUserId) {
        if (!board.ownerId().equals(requesterUserId)) {
            throw new BusinessException(VoteErrorCode.NOT_HOST);
        }
    }

    private VoteResult toResult(Vote vote, BoardInfo board) {
        List<VoteCast> casts = voteCastRepository.findByVote(vote);

        // 닉네임은 방마다 따로 정하는 값이라 User.nickname(전역)이 아니라
        // 이 방에서의 참여자 닉네임을 써야 한다. 방 정보에 이미 들어 있어 따로 조회하지 않는다
        Map<Long, List<String>> voterNicknamesByCandidate = casts.stream()
                .collect(Collectors.groupingBy(VoteCast::getCandidateId,
                        Collectors.mapping(cast -> board.nicknameOf(cast.getVoter().getId()),
                                Collectors.toList())));

        List<CandidateInfo> cards =
                candidateQueryService.findTallyCards(board, voterNicknamesByCandidate.keySet());
        if (vote.isCastable()) {
            cards = cards.stream()
                    .filter(card -> !card.soldOut())
                    .toList();
        }

        long participantCount = board.members().size();
        long votedCount = casts.stream()
                .map(cast -> cast.getVoter().getId())
                .distinct()
                .count();

        List<CandidateTally> candidateTallies = cards.stream()
                .map(card -> toTally(card,
                        voterNicknamesByCandidate.getOrDefault(card.id(), List.of()),
                        participantCount))
                .toList();

        return new VoteResult(
                vote.getId(), board.id(), vote.getStatus(), vote.getClosedAt(), vote.getShareCode(),
                (int) participantCount, (int) votedCount, candidateTallies,
                winners(candidateTallies), vote.getVersion());
    }

    private CandidateTally toTally(CandidateInfo card, List<String> voterNicknames,
                                    long participantCount) {
        int voteCount = voterNicknames.size();
        int percentage = participantCount == 0
                ? 0
                : (int) Math.round(voteCount * 100.0 / participantCount);
        return new CandidateTally(card, voteCount, percentage, voterNicknames);
    }

    // 최다 득표 후보가 여럿이면 모두 공동 1위, 득표가 하나도 없으면 1위는 없다
    private List<CandidateTally> winners(List<CandidateTally> candidateTallies) {
        int maxVotes = candidateTallies.stream().mapToInt(CandidateTally::voteCount).max().orElse(0);
        if (maxVotes == 0) {
            return List.of();
        }
        return candidateTallies.stream()
                .filter(tally -> tally.voteCount() == maxVotes)
                .toList();
    }
}
