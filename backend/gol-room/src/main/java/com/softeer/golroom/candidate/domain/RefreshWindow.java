package com.softeer.golroom.candidate.domain;

import java.time.Duration;
import java.time.LocalDateTime;

// 시각 비교를 서비스에 두면 응답 조립과 섞여 경계값을 시험할 자리가 사라진다
public record RefreshWindow(LocalDateTime refreshedAt, Duration cooldown) {

    public RefreshWindow {
        if (refreshedAt == null) {
            throw new IllegalArgumentException("마지막 새로고침 시각이 없습니다");
        }
        if (cooldown == null || cooldown.isNegative()) {
            throw new IllegalArgumentException("쿨다운이 올바르지 않습니다: " + cooldown);
        }
    }

    // 경계는 열림이다. 화면이 적어 준 시각에 눌렀는데 거절당하면 안 된다
    public boolean isOpenAt(LocalDateTime now) {
        return !now.isBefore(nextOpenAt());
    }

    public LocalDateTime nextOpenAt() {
        return refreshedAt.plus(cooldown);
    }
}
