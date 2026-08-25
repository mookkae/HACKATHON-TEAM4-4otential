package com.softeer.golroom.candidate.infrastructure;

import com.softeer.golroom.candidate.domain.AccommodationLink;
import com.softeer.golroom.candidate.domain.CancellationPolicy;
import com.softeer.golroom.candidate.domain.CheckInOut;
import com.softeer.golroom.candidate.domain.ParsedRoom;
import com.softeer.golroom.candidate.domain.ParsedStay;
import com.softeer.golroom.candidate.domain.Platform;
import com.softeer.golroom.candidate.domain.RoomPrice;
import com.softeer.golroom.candidate.domain.StayQuery;
import java.net.URI;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class YanoljaAccommodationReader implements AccommodationReader {

    private static final String BASE = "https://nol.yanolja.com/stay/domestic/";
    private static final String FREE_CANCEL = "무료취소";

    private final HttpPageLoader pageLoader;
    private final ObjectMapper objectMapper;

    @Override
    public Platform platform() {
        return Platform.YANOLJA;
    }

    @Override
    public ParsedStay read(AccommodationLink link, StayQuery query) {
        return parse(pageLoader.load(url(link, query)));
    }

    // checkin 이나 startDate 로 보내면 야놀자는 조용히 무시하고 1박 가격을 준다.
    // 200 이 오기 때문에 이름이 틀린 것을 응답만으로는 알 수 없다.
    // adultCount 는 지금 가격에도 방 목록에도 영향이 없지만 야놀자가 쓰는 이름이라 맞춰 둔다
    @Override
    public URI url(AccommodationLink link, StayQuery query) {
        return UriComponentsBuilder.fromUriString(BASE + link.stayId())
                .queryParam("checkInDate", query.checkIn())
                .queryParam("checkOutDate", query.checkOut())
                .queryParam("adultCount", query.guests())
                .build(true).toUri();
    }

    @Override
    public ParsedStay parse(String html) {
        JsonNode stayData = RscFlight.findFirstWith(objectMapper, html, "roomTypes");
        SchemaOrgStay stay = SchemaOrgStay.from(stayData.path("googleStructuredData"));

        return new ParsedStay(stay.name(), stay.address(),
                stayData.path("atf").path("locationDescription").asString(null),
                stay.latitude(), stay.longitude(), stay.imageUrl(), stay.amenities(),
                toRooms(stayData.path("roomTypes")));
    }

    // 한 객실 타입에 요금제가 여럿 달리고 가격과 혜택이 각각 다르다.
    // 객실 타입을 단위로 잡으면 24개 상품이 11개로 뭉개진다
    private List<ParsedRoom> toRooms(JsonNode roomTypes) {
        List<ParsedRoom> parsed = new ArrayList<>();

        for (JsonNode roomType : roomTypes) {
            String name = roomType.path("roomTypeInfo").path("roomTypeName").asString(null);
            String image = imageOf(roomType);
            for (JsonNode ratePlan : roomType.path("ratePlans")) {
                parsed.add(toRoom(ratePlan, name, image));
            }
        }
        return parsed;
    }

    private ParsedRoom toRoom(JsonNode ratePlan, String name, String image) {
        JsonNode price = ratePlan.path("price");
        long total = price.path("cartTotalRate").asLong();
        String checkIn = ratePlan.path("checkInTime").asString(null);
        String checkOut = ratePlan.path("checkOutTime").asString(null);

        return new ParsedRoom(
                ratePlan.path("ratePlanId").asString(),
                name,
                new RoomPrice(total, rackRate(price, total)),
                new CheckInOut(checkIn, toTime(checkIn), checkOut, toTime(checkOut)),
                cancellationPolicy(ratePlan),
                benefitOf(ratePlan),
                price.path("soldOut").asBoolean(false),
                image);
    }

    // 조식이나 라운지 이용 같은 요금제 혜택이다. 조회 날짜에 따라 통째로 비기도 한다
    private String benefitOf(JsonNode ratePlan) {
        for (JsonNode line : ratePlan.path("descriptions")) {
            String text = line.asString("").trim();
            if (!text.isEmpty() && !".".equals(text)) {
                return text.length() > 200 ? text.substring(0, 200) : text;
            }
        }
        return null;
    }

    // 5박 조회에서는 cancelPolicy 가 통째로 비고 filters 에만 무료취소가 남는다
    private CancellationPolicy cancellationPolicy(JsonNode ratePlan) {
        String text = ratePlan.path("cancelPolicy").path("text").asString(null);
        boolean free = FREE_CANCEL.equals(text) || hasFreeCancelFilter(ratePlan);
        return new CancellationPolicy(free, text);
    }

    private boolean hasFreeCancelFilter(JsonNode ratePlan) {
        for (JsonNode filter : ratePlan.path("filters")) {
            if (FREE_CANCEL.equals(filter.path("name").asString(""))) {
                return true;
            }
        }
        return false;
    }

    // rackRate 는 "1,341,100" 처럼 콤마가 든 문자열이고 절반은 비어 있다
    private Long rackRate(JsonNode price, long total) {
        String formatted = price.path("rackRate").asString(null);
        if (formatted == null || formatted.isBlank()) {
            return null;
        }
        long rack = Long.parseLong(formatted.replace(",", ""));
        return rack >= total ? rack : null;
    }

    private LocalTime toTime(String text) {
        if (text == null) {
            return null;
        }
        try {
            return LocalTime.parse(text);
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    private String imageOf(JsonNode roomType) {
        JsonNode photos = roomType.path("roomTypeInfo").path("photos");
        if (photos.isArray() && !photos.isEmpty()) {
            return photos.get(0).path("photoURL").asString(null);
        }
        return null;
    }
}
