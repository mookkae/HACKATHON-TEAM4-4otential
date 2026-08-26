package com.softeer.golroom.candidate.presentation.response;

import com.softeer.golroom.candidate.application.dto.CandidateInfo;
import java.util.List;
import org.springframework.data.domain.Page;

// 다른 목록 응답은 배열을 그대로 내려주지만, 목록 머리말이 "등록된 숙소 후보 2개" 처럼 전체 개수를 쓰고
// 아래로 내렸을 때 더 가져올 것이 있는지 알아야 해서 개수와 함께 감싼다.
//
// totalElements 는 필터를 적용한 뒤의 개수다. 조건을 걸어 놓고 방 전체 개수를 보여주면
// 화면의 숫자와 목록의 길이가 어긋난다
public record CandidatePageResponse(
        List<CandidateResponse> candidates,
        int page,
        int size,
        long totalElements,
        boolean hasNext
) {

    public static CandidatePageResponse from(Page<CandidateInfo> page) {
        return new CandidatePageResponse(
                page.getContent().stream().map(CandidateResponse::from).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.hasNext());
    }
}
