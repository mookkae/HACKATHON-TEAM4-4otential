package com.softeer.golroom.candidate.application;

import com.softeer.golroom.board.application.dto.BoardInfo;
import com.softeer.golroom.candidate.application.dto.CandidateInfo;
import com.softeer.golroom.candidate.domain.RoomCandidate;
import com.softeer.golroom.candidate.domain.RoomCandidateRepository;
import com.softeer.golroom.comment.application.CommentQueryService;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 후보 도메인의 읽기 창구. vote 와 comment 는 이 클래스만 보고 RoomCandidateRepository 는 보지 않는다
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CandidateQueryService {

    private final RoomCandidateRepository candidateRepository;
    private final CommentQueryService commentQueryService;

    public boolean hasLiveCandidate(String boardCode) {
        return candidateRepository.existsByBoardCodeAndDeletedFalse(boardCode);
    }

    public boolean hasVotableCandidate(String boardCode) {
        return candidateRepository.existsByBoardCodeAndDeletedFalseAndSoldOutFalse(boardCode);
    }

    public boolean isLive(String boardCode, Long candidateId) {
        return candidateRepository.findByIdAndBoardCode(candidateId, boardCode)
                .filter(candidate -> !candidate.isDeleted())
                .isPresent();
    }

    // 지워진 후보에도 코멘트는 남아 있어야 해서 조회 경로는 존재만 본다
    public boolean exists(String boardCode, Long candidateId) {
        return candidateRepository.findByIdAndBoardCode(candidateId, boardCode).isPresent();
    }

    public Optional<CandidateInfo> findLive(BoardInfo board, Long candidateId) {
        return candidateRepository.findByIdAndBoardCode(candidateId, board.code())
                .filter(candidate -> !candidate.isDeleted())
                .map(candidate -> CandidateInfo.of(candidate, board));
    }

    public Optional<CandidateInfo> findVotable(BoardInfo board, Long candidateId) {
        return candidateRepository.findByIdAndBoardCode(candidateId, board.code())
                .filter(candidate -> !candidate.isDeleted() && !candidate.isSoldOut())
                .map(candidate -> CandidateInfo.of(candidate, board));
    }

    // 지워졌다고 표를 빼면 이미 마감된 투표의 결과가 나중에 달라진다
    public List<CandidateInfo> findTallyCards(BoardInfo board, Collection<Long> votedCandidateIds) {
        Map<Long, RoomCandidate> cards = new LinkedHashMap<>();
        candidateRepository.findAllByBoardCodeAndDeletedFalse(board.code())
                .forEach(candidate -> cards.put(candidate.getId(), candidate));
        if (!votedCandidateIds.isEmpty()) {
            candidateRepository.findAllByBoardCodeAndIdIn(board.code(), votedCandidateIds)
                    .forEach(candidate -> cards.put(candidate.getId(), candidate));
        }

        Map<Long, Long> commentCounts = commentQueryService.countsByCandidateIds(cards.keySet());

        return cards.values().stream()
                // 목록 화면과 같은 규칙으로 고를 수 없는 카드를 뒤로 민다
                .sorted(Comparator.comparing(RoomCandidate::isDeleted)
                        .thenComparing(RoomCandidate::isSoldOut)
                        .thenComparing(RoomCandidate::getId))
                .map(candidate -> CandidateInfo.of(
                        candidate, board, commentCounts.getOrDefault(candidate.getId(), 0L)))
                .toList();
    }
}
