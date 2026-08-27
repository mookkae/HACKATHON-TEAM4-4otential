package com.softeer.golroom.candidate.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.softeer.golroom.candidate.domain.AccommodationLink;
import com.softeer.golroom.candidate.domain.ParsedRoom;
import com.softeer.golroom.candidate.domain.ParsedStay;
import com.softeer.golroom.candidate.domain.StayQuery;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.json.JsonMapper;

class AirbnbAccommodationReaderTest {

    private static final AccommodationLink LINK =
            AccommodationLink.parse("https://www.airbnb.co.kr/rooms/1733000444010971314");
    private static final StayQuery QUERY =
            StayQuery.of(LocalDate.of(2026, 9, 10), LocalDate.of(2026, 9, 11), 3);

    private final AirbnbAccommodationReader reader =
            new AirbnbAccommodationReader(new HttpPageLoader(), JsonMapper.builder().build());

    // 에어비앤비 링크는 이미 방 하나를 가리키므로 선택 단계가 없다.
    // 가격은 HTML 이 아니라 StaysPdpBookItQuery 에서 오고 "₩300,000" 문자열로 내려온다
    @DisplayName("에어비앤비 링크에서 방 하나와 총액을 읽는다")
    @Test
    void parsesSingleRoomWithPrice() throws Exception {
        // when
        ParsedStay stay = parse("fixtures/airbnb-bookit.json");

        // then
        assertThat(stay.name()).isEqualTo("보테라 스마트하우스");
        assertThat(stay.latitude()).isEqualTo(37.5136);
        assertThat(stay.amenities()).contains("바다 전망", "세탁기");
        assertThat(stay.rooms()).hasSize(1);

        ParsedRoom room = stay.rooms().getFirst();
        // then : "1박 x ₩300,000" 이므로 총액이 300,000 이다
        assertThat(room.price().totalWon()).isEqualTo(300_000L);
        // then : 에어비앤비는 정가를 주지 않으므로 할인율이 없다
        assertThat(room.price().originalWon()).isNull();
        assertThat(room.soldOut()).isFalse();
        assertThat(room.cancellationPolicy().free()).isTrue();
        assertThat(room.cancellationPolicy().displayText()).contains("무료 취소");

        // then : 시각 하나로 줄일 수 없는 범위라 문구만 남기고 비교용 시각은 비운다
        assertThat(room.checkInOut().checkInText()).isEqualTo("체크인 시간: 오후 3:00~오후 8:00");
        assertThat(room.checkInOut().checkOutText()).isEqualTo("체크아웃 시간: 오전 11:00 전까지");
        assertThat(room.checkInOut().checkInFrom()).isNull();
    }

    // 9/18~9/20 은 달력상 예약이 막힌 구간이다. 이때 에어비앤비는 200 을 주면서
    // structuredDisplayPrice 만 null 로 비운다 — 에러가 아니므로 카드는 만들어져야 한다
    @DisplayName("예약이 불가능한 날짜면 가격이 비고 품절로 잡힌다")
    @Test
    void marksSoldOutWhenUnavailable() throws Exception {
        // when
        ParsedRoom room = parse("fixtures/airbnb-bookit-unavailable.json").rooms().getFirst();

        // then
        assertThat(room.price()).isNull();
        assertThat(room.soldOut()).isTrue();
        // then : 가격이 없어도 이름은 남아 카드가 만들어진다
        assertThat(room.name()).isNotBlank();
    }

    // 할인 중이면 primaryLine 에서 price 가 통째로 빠지고
    // discountedPrice / originalPrice 가 대신 온다
    @DisplayName("할인 중이면 할인가를 총액으로, 할인 전 금액을 정가로 읽는다")
    @Test
    void parsesDiscountedPrice() throws Exception {
        // when
        ParsedRoom room = parse("fixtures/airbnb-bookit-discounted.json").rooms().getFirst();

        // then : "2박 x ₩53,500" 을 할인한 총액이 107,000 이다
        assertThat(room.price().totalWon()).isEqualTo(107_000L);
        assertThat(room.price().originalWon()).isEqualTo(120_224L);
        // then : 10.99% 를 내림한 값이다
        assertThat(room.price().discountRate()).isEqualTo(10);
        assertThat(room.soldOut()).isFalse();
    }

    @DisplayName("숙소 조회 URL 에 골룸방의 날짜와 인원이 붙는다")
    @Test
    void buildsUrlFromStayQuery() {
        // when & then
        assertThat(reader.url(LINK, QUERY)).hasToString(
                "https://www.airbnb.co.kr/rooms/1733000444010971314"
                        + "?check_in=2026-09-10&check_out=2026-09-11&adults=3");
    }

    private ParsedStay parse(String bookItFixture) throws Exception {
        return reader.parse(
                read("fixtures/airbnb-1733000444010971314.html"),
                read("fixtures/airbnb-sections.json"),
                read(bookItFixture));
    }

    private String read(String path) throws Exception {
        return new String(new ClassPathResource(path).getContentAsByteArray(),
                StandardCharsets.UTF_8);
    }
}
