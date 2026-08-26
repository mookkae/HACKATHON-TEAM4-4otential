package com.softeer.golroom.support;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

// 여행이 끝난 방은 지난 날짜로 만들 수 없어 통합 테스트에서 재현할 방법이 없다.
// 방을 정상으로 만든 뒤 오늘을 체크아웃 다음 날로 옮겨 같은 상태를 만든다
public class MutableClock extends Clock {

    // 이 시계를 쓰는 통합 테스트의 요청 본문이 그 뒤 날짜로 방을 만든다
    public static final LocalDate DEFAULT_TODAY = LocalDate.of(2026, 9, 1);

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    private Instant instant;

    public MutableClock(LocalDate today) {
        this.instant = today.atStartOfDay(ZONE).toInstant();
    }

    // 빈은 테스트마다 새로 만들어지지 않는다. 옮겨 둔 시각을 되돌리지 않으면
    // 다음 테스트가 '지난 날짜' 로 방을 만들지 못해 줄줄이 깨진다
    public void reset() {
        moveTo(DEFAULT_TODAY);
    }

    public void moveTo(LocalDate today) {
        this.instant = today.atStartOfDay(ZONE).toInstant();
    }

    @Override
    public ZoneId getZone() {
        return ZONE;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }

    @Override
    public Instant instant() {
        return instant;
    }

    @TestConfiguration
    public static class Config {

        @Bean
        @Primary
        public MutableClock testClock() {
            return new MutableClock(DEFAULT_TODAY);
        }
    }
}
