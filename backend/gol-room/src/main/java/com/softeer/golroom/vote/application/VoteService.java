package com.softeer.golroom.vote.application;

import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.BoardMember;
import com.softeer.golroom.board.domain.BoardMemberRepository;
import com.softeer.golroom.board.domain.BoardRepository;
import com.softeer.golroom.board.exception.BoardErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.infrastructure.candidate.CandidateInfo;
import com.softeer.golroom.infrastructure.candidate.CandidateService;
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
import com.softeer.golroom.user.domain.User;
import com.softeer.golroom.user.domain.UserRepository;
import com.softeer.golroom.user.exception.UserErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VoteService {

    private final VoteRepository voteRepository;
    private final VoteCastRepository voteCastRepository;
    private final BoardRepository boardRepository;
    private final BoardMemberRepository boardMemberRepository;
    private final CandidateService candidateService;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public VoteResult create(String boardCode, Long requesterUserId) {
        Board board = boardRepository.findByCode(boardCode)
                .orElseThrow(() -> new BusinessException(BoardErrorCode.BOARD_NOT_FOUND));

        ensureHost(board, requesterUserId);

        if (voteRepository.existsByBoardAndStatus(board, VoteStatus.OPEN)) {
            throw new BusinessException(VoteErrorCode.VOTE_ALREADY_OPEN);
        }
        if (candidateService.getActiveCandidates(board.getId()).isEmpty()) {
            throw new BusinessException(VoteErrorCode.NO_CANDIDATES);
        }

        Vote vote = voteRepository.save(Vote.open(board));
        eventPublisher.publishEvent(new VoteStarted(
                UUID.randomUUID().toString(), board.getId(), vote.getId(),
                board.getOwner().getId(), boardNickname(board, board.getOwner()), LocalDateTime.now()));
        return toResult(vote);
    }

    @Transactional
    public VoteResult close(Long voteId, Long requesterUserId) {
        Vote vote = findVote(voteId);

        ensureHost(vote.getBoard(), requesterUserId);

        if (!vote.isCastable()) {
            throw new BusinessException(VoteErrorCode.VOTE_CLOSED);
        }

        Board board = vote.getBoard();
        vote.close(UUID.randomUUID().toString());
        eventPublisher.publishEvent(new VoteSnapshotChanged(vote.getId()));
        eventPublisher.publishEvent(new VoteEnded(
                UUID.randomUUID().toString(), board.getId(), vote.getId(),
                board.getOwner().getId(), boardNickname(board, board.getOwner()), LocalDateTime.now()));
        return toResult(vote);
    }

    @Transactional
    public VoteResult cast(Long voteId, Long candidateId, Long voterUserId) {
        Vote vote = findVote(voteId);
        Board board = vote.getBoard();
        User voter = userRepository.findById(voterUserId)
                .orElseThrow(() -> new BusinessException(UserErrorCode.UNIDENTIFIED));

        ensureMember(board, voter);

        if (!vote.isCastable()) {
            throw new BusinessException(VoteErrorCode.VOTE_CLOSED);
        }

        CandidateInfo candidate = candidateService.getCandidate(board.getId(), candidateId)
                .filter(CandidateInfo::active)
                .orElseThrow(() -> new BusinessException(VoteErrorCode.CANDIDATE_NOT_FOUND));

        if (voteCastRepository.existsByVoteAndCandidateIdAndVoter(vote, candidate.candidateId(), voter)) {
            throw new BusinessException(VoteErrorCode.DUPLICATE_CAST);
        }

        try {
            voteCastRepository.save(VoteCast.of(vote, candidate.candidateId(), voter));
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(VoteErrorCode.DUPLICATE_CAST);
        }

        eventPublisher.publishEvent(new VoteSnapshotChanged(vote.getId()));
        return toResult(vote);
    }

    public VoteResult getResult(Long voteId, Long requesterUserId) {
        Vote vote = findVote(voteId);
        User requester = userRepository.findById(requesterUserId)
                .orElseThrow(() -> new BusinessException(UserErrorCode.UNIDENTIFIED));

        ensureMember(vote.getBoard(), requester);

        return toResult(vote);
    }

    // 멤버십 검증 없이 스냅샷만 만든다. SSE 브로드캐스트는 구독 시점에 이미 멤버십을 확인한
    // 클라이언트에게 서버 내부에서 보내는 것이므로 여기서 다시 확인할 필요가 없다.
    public VoteResult getSnapshot(Long voteId) {
        return toResult(findVote(voteId));
    }

    // 공유 코드 조회는 비로그인 접근이라 멤버십 검증을 하지 않는다
    public ShareResult getResultByShareCode(String shareCode) {
        Vote vote = voteRepository.findByShareCode(shareCode)
                .orElseThrow(() -> new BusinessException(VoteErrorCode.VOTE_NOT_FOUND));

        VoteResult result = toResult(vote);
        return new ShareResult(result.voteId(), result.boardId(), result.closedAt(), result.winners());
    }

    private void ensureMember(Board board, User user) {
        if (!boardMemberRepository.existsByBoardAndUser(board, user)) {
            throw new BusinessException(BoardErrorCode.NOT_A_MEMBER);
        }
    }

    private Vote findVote(Long voteId) {
        return voteRepository.findById(voteId)
                .orElseThrow(() -> new BusinessException(VoteErrorCode.VOTE_NOT_FOUND));
    }

    // 방장은 BoardService.create 시점에 항상 그 방의 BoardMember로 저장되는 불변조건이 있다.
    // 여기서 못 찾으면 사용자 요청이 잘못된 게 아니라 그 불변조건이 깨진 것이므로,
    // BusinessException이 아니라 방어적 프로그래밍용 unchecked exception으로 알린다
    private String boardNickname(Board board, User user) {
        return boardMemberRepository.findByBoardAndUser(board, user)
                .map(BoardMember::getNickname)
                .orElseThrow(() -> new IllegalStateException(
                        "BoardMember not found for board=" + board.getId() + ", user=" + user.getId()));
    }

    private void ensureHost(Board board, Long requesterUserId) {
        if (!board.getOwner().getId().equals(requesterUserId)) {
            throw new BusinessException(VoteErrorCode.NOT_HOST);
        }
    }

    private VoteResult toResult(Vote vote) {
        Board board = vote.getBoard();
        List<CandidateInfo> allCandidates = candidateService.getAllCandidates(board.getId());
        List<VoteCast> casts = voteCastRepository.findByVote(vote);

        // 닉네임은 방마다 따로 정하는 값이라 User.nickname(전역)이 아니라
        // 이 방에서의 BoardMember.nickname을 써야 한다. 캐스팅마다 조회하면 N+1이 생기므로
        // 방의 참여자를 한 번에 모아 매핑 테이블로 만들어 둔다
        Map<Long, String> nicknameByUserId = boardMemberRepository.findAllByBoardOrderByIdAsc(board).stream()
                .collect(Collectors.toMap(member -> member.getUser().getId(), BoardMember::getNickname));

        Map<Long, List<String>> voterNicknamesByCandidate = casts.stream()
                .collect(Collectors.groupingBy(VoteCast::getCandidateId,
                        Collectors.mapping(cast -> nicknameByUserId.get(cast.getVoter().getId()),
                                Collectors.toList())));

        long participantCount = boardMemberRepository.countByBoard(board);
        long votedCount = casts.stream()
                .map(cast -> cast.getVoter().getId())
                .distinct()
                .count();

        List<CandidateTally> candidateTallies = allCandidates.stream()
                .map(candidate -> toTally(candidate,
                        voterNicknamesByCandidate.getOrDefault(candidate.candidateId(), List.of()),
                        participantCount))
                .toList();

        List<CandidateTally> winners = winners(candidateTallies);

        return new VoteResult(
                vote.getId(), board.getId(), vote.getStatus(), vote.getClosedAt(), vote.getShareCode(),
                (int) participantCount, (int) votedCount, candidateTallies, winners);
    }

    private CandidateTally toTally(CandidateInfo candidate, List<String> voterNicknames,
                                    long participantCount) {
        int voteCount = voterNicknames.size();
        int percentage = participantCount == 0
                ? 0
                : (int) Math.round(voteCount * 100.0 / participantCount);
        return new CandidateTally(candidate.candidateId(), candidate.title(), candidate.price(),
                candidate.originalUrl(), voteCount, percentage, voterNicknames);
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
