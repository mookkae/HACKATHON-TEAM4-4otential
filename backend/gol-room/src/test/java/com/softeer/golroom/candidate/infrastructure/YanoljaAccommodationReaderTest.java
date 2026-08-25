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

class YanoljaAccommodationReaderTest {

    private static final AccommodationLink LINK =
            AccommodationLink.parse("https://nol.yanolja.com/stay/domestic/3000775");
    private static final StayQuery QUERY =
            StayQuery.of(LocalDate.of(2026, 9, 6), LocalDate.of(2026, 9, 11), 2);

    private final YanoljaAccommodationReader reader =
            new YanoljaAccommodationReader(new HttpPageLoader(), JsonMapper.builder().build());

    // 한 객실 타입에 요금제가 여럿 붙고 가격과 혜택이 각각 다르다.
    // 후보 카드가 가리키는 것은 예약 가능한 상품 하나, 즉 요금제다
    @DisplayName("객실 타입이 아니라 요금제 단위로 방 목록을 읽는다")
    @Test
    void parsesRoomsPerRatePlan() throws Exception {
        // when
        ParsedStay stay = reader.parse(fixture());

        // then
        assertThat(stay.name()).isEqualTo("그랜드 워커힐 서울");
        assertThat(stay.address()).isEqualTo("서울특별시 광진구 워커힐로 177");
        assertThat(stay.amenities()).contains("실내 수영장");

        // then : 카드의 "해변 도보 5분" 자리. 주소와 별개이고 schema.org 밖에 있다
        assertThat(stay.locationDescription()).isEqualTo("광나루역 1.30km");

        // then : 픽스처는 객실 타입 11개에 요금제 24개다. 요금제 단위로 세는지 확인한다
        assertThat(stay.rooms()).hasSize(24);

        // then : 요금제 id 가 방을 가리키므로 겹치면 안 된다
        assertThat(stay.rooms()).extracting(ParsedRoom::externalRoomId).doesNotHaveDuplicates();
    }

    @DisplayName("정가를 주지 않는 요금제는 할인율을 비운다")
    @Test
    void leavesDiscountRateEmptyWithoutRackRate() throws Exception {
        // when : 5박 픽스처는 요금제 24개 중 12개가 정가 없이 온다
        var rooms = reader.parse(fixture()).rooms();

        // then
        assertThat(rooms).allSatisfy(room -> assertThat(room.price().totalWon()).isPositive());
        assertThat(rooms).anySatisfy(room -> assertThat(room.price().originalWon()).isNull());
        assertThat(rooms).anySatisfy(room -> assertThat(room.price().discountRate()).isNotNull());
    }

    // 5박 조회에서는 cancelPolicy 가 24/24 전부 null 이고 filters 에만 무료취소가 남는다.
    // 폴백이 없으면 야놀자 카드의 취소정책 줄이 항상 빈칸이 된다
    @DisplayName("취소 문구가 없으면 filters 의 무료취소 여부로 표시 문구를 만든다")
    @Test
    void fallsBackToFiltersForCancellation() throws Exception {
        // when
        ParsedRoom room = reader.parse(fixture()).rooms().getFirst();

        // then
        assertThat(room.cancellationPolicy().free()).isTrue();
        assertThat(room.cancellationPolicy().displayText()).isEqualTo("무료취소");
        assertThat(room.checkInOut().checkInFrom()).isEqualTo(LocalTime.of(15, 0));
    }

    // checkin 이나 startDate 로 보내면 야놀자는 200 과 함께 1박 가격을 돌려준다.
    // 이름이 틀렸다는 신호가 응답에 없어서 요청 URL 을 직접 단언한다
    @DisplayName("조회 URL 에 checkInDate/checkOutDate/adultCount 가 붙는다")
    @Test
    void buildsUrlWithYanoljaParameterNames() {
        // when & then
        assertThat(reader.url(LINK, QUERY)).hasToString(
                "https://nol.yanolja.com/stay/domestic/3000775"
                        + "?checkInDate=2026-09-06&checkOutDate=2026-09-11&adultCount=2");
    }

    private String fixture() throws Exception {
        return new String(
                new ClassPathResource("fixtures/yanolja-3000775.html").getContentAsByteArray(),
                StandardCharsets.UTF_8);
    }
}
