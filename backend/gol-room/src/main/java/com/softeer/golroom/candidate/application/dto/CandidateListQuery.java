package com.softeer.golroom.candidate.application.dto;

import com.softeer.golroom.candidate.application.CandidateSort;
import java.time.LocalTime;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

// 화면이 고른 정렬과 필터, 그리고 몇 번째 페이지인지. 조건을 넘기지 않은 자리는 null 로 둔다
public record CandidateListQuery(
        CandidateSort sort,
        Boolean freeCancellation,
        LocalTime checkInBefore,
        LocalTime checkOutAfter,
        int page,
        int size
) {

    public Pageable pageable() {
        return PageRequest.of(page, size, sort.sort());
    }
}
