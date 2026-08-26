package com.softeer.golroom.candidate.application.dto;

// 손대지 않은 카드는 확인 시각도 그대로라 다음 새로고침에서 먼저 대상이 된다
public record RefreshResult(
        int refreshed,
        int remaining,
        RefreshStatusInfo status
) {
}
