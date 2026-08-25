package com.softeer.golroom.candidate.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class RscFlightTest {

    // 야놀자는 HTML 안에 완결된 JSON 을 두지 않는다.
    // push 조각을 이어붙이고 줄 단위로 자른 뒤에야 파싱되는 줄이 나온다
    @DisplayName("RSC 스트림에서 방 목록을 담은 노드를 찾아낸다")
    @Test
    void findsNodeContainingRoomTypes() throws Exception {
        // given
        String html = new String(
                new ClassPathResource("fixtures/yanolja-3000775.html").getContentAsByteArray(),
                StandardCharsets.UTF_8);

        // when
        JsonNode stayData = RscFlight.findFirstWith(JsonMapper.builder().build(), html, "roomTypes");

        // then
        assertThat(stayData.path("roomTypes").isArray()).isTrue();
        assertThat(stayData.path("roomTypes")).isNotEmpty();

        // then : 같은 노드에 숙소 정보도 함께 있어 요청을 한 번만 보낸다
        assertThat(stayData.path("googleStructuredData").path("name").asString())
                .isEqualTo("그랜드 워커힐 서울");
    }
}
