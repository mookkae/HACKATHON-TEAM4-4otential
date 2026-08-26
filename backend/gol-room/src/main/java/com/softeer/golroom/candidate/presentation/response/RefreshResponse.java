package com.softeer.golroom.candidate.presentation.response;

import com.softeer.golroom.candidate.application.dto.RefreshResult;

public record RefreshResponse(
        int refreshed,
        int remaining
) {

    public static RefreshResponse from(RefreshResult result) {
        return new RefreshResponse(result.refreshed(), result.remaining());
    }
}
