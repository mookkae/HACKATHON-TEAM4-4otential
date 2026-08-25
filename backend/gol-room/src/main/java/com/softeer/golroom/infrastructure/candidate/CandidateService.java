package com.softeer.golroom.infrastructure.candidate;

import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// #23이 Candidate 도메인을 완성하면 이 클래스만 실제 테이블 조회로 교체한다.
// 구현체가 하나뿐이라 별도 인터페이스는 두지 않는다 (chat-notification-design.md §4.1과 같은 원칙)
@Component
@RequiredArgsConstructor
public class CandidateService {

    private final CandidateRepository candidateRepository;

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
