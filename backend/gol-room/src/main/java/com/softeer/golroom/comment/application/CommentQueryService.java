package com.softeer.golroom.comment.application;

import com.softeer.golroom.comment.domain.CandidateCommentCount;
import com.softeer.golroom.comment.domain.CommentRepository;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 코멘트 도메인의 읽기 창구. 쓰기와 나눠 둬야 candidate 와 comment 가 서로 부르면서도 빈 순환이 없다
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommentQueryService {

    private final CommentRepository commentRepository;

    // 후보 목록을 조립하는 쪽에서 카드마다 붙일 코멘트 수를 한 번에 가져간다
    public Map<Long, Long> countsByCandidateIds(Collection<Long> candidateIds) {
        if (candidateIds.isEmpty()) {
            return Map.of();
        }
        return commentRepository.countGroupedByCandidateId(candidateIds).stream()
                .collect(Collectors.toMap(
                        CandidateCommentCount::candidateId, CandidateCommentCount::count));
    }
}
