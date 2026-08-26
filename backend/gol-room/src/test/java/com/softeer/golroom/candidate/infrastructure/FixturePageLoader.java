package com.softeer.golroom.candidate.infrastructure;

import com.softeer.golroom.candidate.exception.CandidateErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ClassPathResource;

// 진짜 파서를 그대로 두고 네트워크만 걷어낸다.
// 파서까지 가짜로 만들면 정작 깨지기 쉬운 부분이 통합 테스트에서 빠진다
public class FixturePageLoader extends HttpPageLoader {

    // 숙소 사이트가 응답하지 않는 상황을 만들 때 켠다
    private boolean failing;

    // 조회 기준이 바뀌면 플랫폼이 주는 방 목록 자체가 달라진다.
    // 담아둔 방이 그 목록에서 빠진 상황을 만들 때 켠다
    private boolean roomGone;

    public void failNextReads() {
        this.failing = true;
    }

    public void dropFirstRoom() {
        this.roomGone = true;
    }

    public void reset() {
        this.failing = false;
        this.roomGone = false;
    }

    @Override
    public String load(URI url, Map<String, String> headers) {
        if (failing) {
            throw new BusinessException(CandidateErrorCode.LINK_READ_FAILED);
        }
        return read(fixtureFor(url));
    }

    private String fixtureFor(URI url) {
        String host = url.getHost();
        String path = url.getPath();

        if (host.contains("yeogi") || host.contains("goodchoice")) {
            return roomGone
                    ? "fixtures/yeogi-49688-room-gone.html"
                    : "fixtures/yeogi-49688.html";
        }
        if (host.contains("yanolja")) {
            return "fixtures/yanolja-3000775.html";
        }
        if (path.contains("StaysPdpSections")) {
            return "fixtures/airbnb-sections.json";
        }
        if (path.contains("StaysPdpBookItQuery")) {
            return "fixtures/airbnb-bookit.json";
        }
        return "fixtures/airbnb-1733000444010971314.html";
    }

    private String read(String path) {
        try {
            return new String(new ClassPathResource(path).getContentAsByteArray(),
                    StandardCharsets.UTF_8);
        } catch (Exception exception) {
            throw new IllegalStateException("픽스처를 읽지 못했습니다: " + path, exception);
        }
    }

    @TestConfiguration
    public static class Config {

        @Bean
        @Primary
        public FixturePageLoader fixturePageLoader() {
            return new FixturePageLoader();
        }
    }
}
