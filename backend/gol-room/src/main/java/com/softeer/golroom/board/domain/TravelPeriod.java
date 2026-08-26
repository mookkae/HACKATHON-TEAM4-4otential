package com.softeer.golroom.board.domain;

import com.softeer.golroom.board.exception.BoardErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

// 골룸방이 정한 여행 일정. 숙소 조회 URL 이 이 값으로 만들어진다
@Embeddable
public record TravelPeriod(
        // 필드 이름이 곧 컬럼 이름이다. boards.start_date / boards.end_date 를 그대로 이어받는다
        @Column(nullable = false) LocalDate startDate,
        @Column(nullable = false) LocalDate endDate
) {

    // Hibernate 가 행을 읽을 때도 이 생성자를 부른다. 여기에는 "이미 저장된 모든 방이
    // 만족하는" 규칙만 둔다. 지난 날짜 검사를 여기 넣으면 끝난 방을 조회조차 할 수 없다
    public TravelPeriod {
        if (startDate == null || endDate == null || !endDate.isAfter(startDate)) {
            throw new BusinessException(BoardErrorCode.INVALID_PERIOD);
        }
    }

    public static TravelPeriod of(LocalDate startDate, LocalDate endDate) {
        return new TravelPeriod(startDate, endDate);
    }

    public boolean startsBefore(LocalDate today) {
        return startDate.isBefore(today);
    }

    public boolean hasEndedOn(LocalDate today) {
        return today.isAfter(endDate);
    }

    public int nights() {
        return (int) ChronoUnit.DAYS.between(startDate, endDate);
    }
}
