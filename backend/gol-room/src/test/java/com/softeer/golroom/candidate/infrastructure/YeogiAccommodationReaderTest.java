package com.softeer.golroom.candidate.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.softeer.golroom.candidate.domain.AccommodationLink;
import com.softeer.golroom.candidate.domain.ParsedRoom;
import com.softeer.golroom.candidate.domain.ParsedStay;
import com.softeer.golroom.candidate.domain.StayQuery;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.json.JsonMapper;

class YeogiAccommodationReaderTest {

    private final YeogiAccommodationReader reader =
            new YeogiAccommodationReader(new HttpPageLoader(), JsonMapper.builder().build());

    // 저장한 실제 응답을 그대로 넣는다. parse 가 문자열만 받으므로 네트워크도 가짜 객체도 필요 없다
    @DisplayName("여기어때 응답에서 숙소 정보와 방 목록을 읽는다")
    @Test
    void parsesStayAndRooms() throws Exception {
        // when
        ParsedStay stay = reader.parse(fixture());

        // then
        assertThat(stay.name()).isEqualTo("스카이베이호텔 경포");
        assertThat(stay.address()).isEqualTo("강원특별자치도 강릉시 강문동 258-4");
        assertThat(stay.latitude()).isEqualTo(37.8038101576354);
        assertThat(stay.amenities()).contains("수영장", "사우나");

        // then : 대실 전용 방을 걸러낸 수다. 픽스처를 다시 받으면 이 수는 바뀔 수 있다
        assertThat(stay.rooms()).hasSize(19);
    }

    @DisplayName("방마다 5박 총액과 취소정책, 체크인 시각을 읽는다")
    @Test
    void parsesRoomDetails() throws Exception {
        // when
        ParsedRoom room = reader.parse(fixture()).rooms().getFirst();

        // then
        assertThat(room.externalRoomId()).isNotBlank();
        assertThat(room.name()).isNotBlank();

        // then : 1박 단가가 아니라 5박 총액이다. 1박이면 24만원대로 나온다
        assertThat(room.price().totalWon()).isGreaterThan(500_000L);

        // then : 문자열과 비교용 시각을 함께 든다
        assertThat(room.checkInOut().checkInText()).isEqualTo("15:00");
        assertThat(room.checkInOut().checkInFrom()).isEqualTo(LocalTime.of(15, 0));

        // then : cancelType 으로 여부를, cancel 로 마감 문구를 함께 준다
        assertThat(room.cancellationPolicy().free()).isTrue();
        assertThat(room.cancellationPolicy().displayText()).contains("무료취소");
    }

    // 파라미터 이름이 틀려도 여기어때는 200 과 함께 기본 날짜의 가격을 돌려준다.
    // 응답만 봐서는 틀린 줄 알 수 없어서 요청 URL 자체를 단언한다
    @DisplayName("조회 URL 에 골룸방의 날짜와 인원이 붙는다")
    @Test
    void buildsUrlFromStayQuery() {
        // given
        AccommodationLink link =
                AccommodationLink.parse("https://www.yeogi.com/domestic-accommodations/49688");
        StayQuery query = StayQuery.of(LocalDate.of(2026, 9, 6), LocalDate.of(2026, 9, 11), 2);

        // when & then
        assertThat(reader.url(link, query)).hasToString(
                "https://www.yeogi.com/domestic-accommodations/49688"
                        + "?checkIn=2026-09-06&checkOut=2026-09-11&personal=2");
    }

    private String fixture() throws Exception {
        return new String(
                new ClassPathResource("fixtures/yeogi-49688.html").getContentAsByteArray(),
                StandardCharsets.UTF_8);
    }
}
