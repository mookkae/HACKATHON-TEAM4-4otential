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
) {}
