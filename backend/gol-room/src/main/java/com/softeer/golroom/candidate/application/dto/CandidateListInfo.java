package com.softeer.golroom.candidate.application.dto;

import org.springframework.data.domain.Page;

// 목록과 잠금 상태를 한 번에 내린다. 상태를 따로 부르게 하면 화면이 3초마다 도는 조회를 두 번 하게 된다
public record CandidateListInfo(
        Page<CandidateInfo> candidates,
        RefreshStatusInfo refreshStatus
) {
}
