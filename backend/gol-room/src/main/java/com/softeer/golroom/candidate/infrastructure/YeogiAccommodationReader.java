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
public class YeogiAccommodationReader implements AccommodationReader {

    private static final String BASE = "https://www.yeogi.com/domestic-accommodations/";

    private final HttpPageLoader pageLoader;
    private final ObjectMapper objectMapper;

    @Override
    public Platform platform() {
        return Platform.YEOGI;
    }

    @Override
    public ParsedStay read(AccommodationLink link, StayQuery query) {
        return parse(pageLoader.load(url(link, query)));
    }

    @Override
    public URI url(AccommodationLink link, StayQuery query) {
        return UriComponentsBuilder.fromUriString(BASE + link.stayId())
                .queryParam("checkIn", query.checkIn())
                .queryParam("checkOut", query.checkOut())
                .queryParam("personal", query.guests())
                .build(true).toUri();
    }

    @Override
    public ParsedStay parse(String html) {
        SchemaOrgStay stay = SchemaOrgStay.from(
                EmbeddedJson.firstLdJsonOfType(objectMapper, html, "Hotel"));
        JsonNode rooms = EmbeddedJson.scriptById(objectMapper, html, "__NEXT_DATA__")
                .path("props").path("pageProps").path("accommodationInfo").path("rooms");

        return new ParsedStay(stay.name(), stay.address(), null,
                stay.latitude(), stay.longitude(), stay.imageUrl(), stay.amenities(),
                toRooms(rooms));
    }

    private List<ParsedRoom> toRooms(JsonNode rooms) {
        List<ParsedRoom> parsed = new ArrayList<>();

        for (JsonNode room : rooms) {
            JsonNode stay = room.path("stay");
            // 대실 전용 방은 stay 가 null 이다. 걸러내지 않으면 아래에서 전부 터진다
            if (stay.isMissingNode() || stay.isNull()) {
                continue;
            }
            parsed.add(toRoom(room, stay));
        }
        return parsed;
    }

    private ParsedRoom toRoom(JsonNode room, JsonNode stay) {
        JsonNode price = stay.path("price");
        JsonNode label = stay.path("label");
        long total = price.path("discountTotalPrice").asLong();
        Long original = price.path("strikePrice").isNumber()
                ? price.path("strikePrice").asLong()
                : null;
        String checkIn = label.path("checkInTime").asString(null);
        String checkOut = label.path("checkOutTime").asString(null);

        return new ParsedRoom(
                room.path("id").asString(),
                room.path("name").asString(),
                // strikePrice 는 1박 기준으로 오는 경우가 있어 다박 총액보다 낮을 수 있다.
                // 그대로 넘기면 RoomPrice 생성자가 막으므로 여기서 버린다
                new RoomPrice(total, original != null && original >= total ? original : null),
                new CheckInOut(checkIn, toTime(checkIn), checkOut, toTime(checkOut)),
                new CancellationPolicy(
                        "FREE".equals(label.path("cancelType").asString("")),
                        label.path("cancel").asString(null)),
                benefitOf(stay),
                !"OPEN".equals(room.path("additional").path("status").asString("")),
                imageOf(room));
    }

    // "7% 쿠폰 적용가" 처럼 방에 붙는 혜택 문구다. 없는 방이 더 많다
    private String benefitOf(JsonNode stay) {
        for (JsonNode badge : stay.path("badges")) {
            String text = badge.path("text").asString(null);
            if (text != null && !text.isBlank()) {
                return text;
            }
        }
        return null;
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

    // newImages 는 https 인데 images 는 http 라 혼용하면 브라우저가 막는다
    private String imageOf(JsonNode room) {
        JsonNode fresh = room.path("newImages");
        if (fresh.isArray() && !fresh.isEmpty()) {
            return fresh.get(0).path("image").asString(null);
        }
        return null;
    }
}
