package com.softeer.golroom.infrastructure.candidate;

import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.BoardMember;
import com.softeer.golroom.board.domain.BoardMemberRepository;
import com.softeer.golroom.board.domain.BoardRepository;
import com.softeer.golroom.user.domain.User;
import com.softeer.golroom.user.domain.UserRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// #23이 Candidate 도메인을 완성하면 이 클래스만 실제 테이블 조회로 교체한다.
// 구현체가 하나뿐이라 별도 인터페이스는 두지 않는다 (chat-notification-design.md §4.1과 같은 원칙)
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CandidateService {

    private final CandidateRepository candidateRepository;
    private final BoardRepository boardRepository;
    private final BoardMemberRepository boardMemberRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;

    public List<CandidateInfo> getActiveCandidates(Long boardId) {
        return candidateRepository.findByBoardIdAndActiveTrue(boardId).stream()
                .map(this::toInfo)
                .toList();
    }

    public List<CandidateInfo> getAllCandidates(Long boardId) {
        return candidateRepository.findByBoardId(boardId).stream()
                .map(this::toInfo)
                .toList();
    }

    public Optional<CandidateInfo> getCandidate(Long boardId, Long candidateId) {
        return candidateRepository.findByIdAndBoardId(candidateId, boardId)
                .map(this::toInfo);
    }

    @Transactional
    public CandidateInfo create(Long boardId, String title, Integer price, String originalUrl,
                                 Long actorUserId) {
        Candidate candidate = candidateRepository.save(Candidate.of(boardId, title, price, originalUrl));

        Board board = boardRepository.findById(boardId)
                .orElseThrow(() -> new IllegalStateException("Board not found for id=" + boardId));
        User actor = userRepository.findById(actorUserId)
                .orElseThrow(() -> new IllegalStateException("User not found for id=" + actorUserId));

        eventPublisher.publishEvent(new CandidateAdded(
                UUID.randomUUID().toString(), boardId, candidate.getId(), actorUserId,
                boardNickname(board, actor), LocalDateTime.now()));
        return toInfo(candidate);
    }

    // 후보를 등록한 사람은 그 방의 참여자여야만 하는 불변조건이 있다.
    // 여기서 못 찾으면 사용자 요청이 잘못된 게 아니라 그 불변조건이 깨진 것이므로,
    // BusinessException이 아니라 방어적 프로그래밍용 unchecked exception으로 알린다
    private String boardNickname(Board board, User user) {
        return boardMemberRepository.findByBoardAndUser(board, user)
                .map(BoardMember::getNickname)
                .orElseThrow(() -> new IllegalStateException(
                        "BoardMember not found for board=" + board.getId() + ", user=" + user.getId()));
    }

    private CandidateInfo toInfo(Candidate candidate) {
        return new CandidateInfo(
                candidate.getId(),
                candidate.getBoardId(),
                candidate.getTitle(),
                candidate.getPrice(),
                candidate.getOriginalUrl(),
                candidate.isActive());
    }
}
