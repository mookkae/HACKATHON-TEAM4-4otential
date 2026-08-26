package com.softeer.golroom.candidate.domain;

import jakarta.persistence.Embeddable;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

// 골룸방의 여행 날짜와 인원이 그대로 외부 사이트 조회 조건이 된다.
// 붙여넣은 링크에 실려 온 날짜는 쓰지 않는다 — 링크에 날짜가 아예 없는 경우가 있고,
// 그때 플랫폼은 오류 없이 오늘~내일 가격을 돌려주기 때문에 틀린 값을 알아채기 어렵다
@Embeddable
public record StayQuery(
        LocalDate checkIn,
        LocalDate checkOut,
        int guests
) {

    public StayQuery {
        if (checkIn == null || checkOut == null || !checkOut.isAfter(checkIn)) {
            throw new IllegalArgumentException(
                    "조회 기간이 올바르지 않습니다: " + checkIn + " ~ " + checkOut);
        }
        if (guests < 1) {
            throw new IllegalArgumentException("인원이 올바르지 않습니다: " + guests);
        }
    }

    public static StayQuery of(LocalDate checkIn, LocalDate checkOut, int guests) {
        return new StayQuery(checkIn, checkOut, guests);
    }

    public int nights() {
        return (int) ChronoUnit.DAYS.between(checkIn, checkOut);
    }
}
