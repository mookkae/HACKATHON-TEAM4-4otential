package com.softeer.golroom.candidate.application.dto;

// remaining 은 다시 읽지 못해 여전히 예전 기준인 카드 수다
public record RefreshResult(
        int refreshed,
        int remaining
) {
}
