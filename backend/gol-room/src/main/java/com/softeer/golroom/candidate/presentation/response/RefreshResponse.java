package com.softeer.golroom.candidate.presentation.response;

import com.softeer.golroom.candidate.application.dto.RefreshResult;
import java.time.LocalDateTime;

public record RefreshResponse(
        int refreshed,
        int remaining,
        LocalDateTime nextRefreshableAt,
        String lastRefreshedBy
) {

    public static RefreshResponse from(RefreshResult result) {
        return new RefreshResponse(result.refreshed(), result.remaining(),
                result.status().nextRefreshableAt(), result.status().lastRefreshedBy());
    }
}
