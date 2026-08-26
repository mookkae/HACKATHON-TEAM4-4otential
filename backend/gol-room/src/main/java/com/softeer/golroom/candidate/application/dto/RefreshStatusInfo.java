package com.softeer.golroom.candidate.application.dto;

import com.softeer.golroom.candidate.domain.CandidateRefresh;
import com.softeer.golroom.candidate.domain.StayQuery;
import java.time.Duration;
import java.time.LocalDateTime;

// 다시 확인 버튼을 활성으로 그릴지 회색으로 그릴지를 정하는 값.
// 아직 아무도 누르지 않은 방은 둘 다 null 이라 화면이 버튼을 활성으로 그린다
public record RefreshStatusInfo(
        LocalDateTime nextRefreshableAt,
        String lastRefreshedBy
) {

    public static RefreshStatusInfo neverRefreshed() {
        return new RefreshStatusInfo(null, null);
    }

    public static RefreshStatusInfo of(CandidateRefresh refresh, Duration cooldown,
                                       StayQuery current) {
        return new RefreshStatusInfo(
                refresh.nextRefreshableAt(cooldown, current).orElse(null),
                refresh.getRefreshedByNickname());
    }
}
