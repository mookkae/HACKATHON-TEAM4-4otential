package com.softeer.golroom.candidate.domain;

import jakarta.persistence.Embeddable;
import java.time.LocalTime;

// 표시 문구와 비교용 시각을 함께 든다. 에어비앤비는 "오후 3:00~오후 8:00" 처럼 범위를 주므로
// 시각 하나로 줄이면 종료 시각이 사라지고, 문구만 두면 체크인 시간으로 거를 수 없다
@Embeddable
public record CheckInOut(
        String checkInText,
        LocalTime checkInFrom,
        String checkOutText,
        LocalTime checkOutUntil
) {

    public CheckInOut {
        // 시각은 문구를 읽어서 만든다. 문구 없이 시각만 있으면 어딘가에서 잘못 조립된 것이다
        requireTextWhenTimeExists(checkInText, checkInFrom, "체크인");
        requireTextWhenTimeExists(checkOutText, checkOutUntil, "체크아웃");
    }

    private static void requireTextWhenTimeExists(String text, LocalTime time, String label) {
        if (time != null && (text == null || text.isBlank())) {
            throw new IllegalArgumentException(label + " 시각만 있고 표시 문구가 없습니다: " + time);
        }
    }
}
