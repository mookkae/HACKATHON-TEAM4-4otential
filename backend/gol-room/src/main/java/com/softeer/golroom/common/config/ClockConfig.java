package com.softeer.golroom.common.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    // 배포 서버 타임존이 UTC 라 LocalDate.now() 를 그대로 쓰면 한국 시간 오전 9시 이전에는
    // 하루 전 날짜가 나온다. 그 시간대에 오늘 출발하는 방을 만들면 지난 날짜로 잘못 거절된다
    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Asia/Seoul"));
    }
}
