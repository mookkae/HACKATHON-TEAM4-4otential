package com.softeer.golroom.candidate.infrastructure;

import com.softeer.golroom.candidate.domain.AccommodationLink;
import com.softeer.golroom.candidate.domain.CancellationPolicy;
import com.softeer.golroom.candidate.domain.CheckInOut;
import com.softeer.golroom.candidate.domain.ParsedRoom;
import com.softeer.golroom.candidate.domain.ParsedStay;
import com.softeer.golroom.candidate.domain.Platform;
import com.softeer.golroom.candidate.domain.RoomPrice;
import com.softeer.golroom.candidate.domain.StayQuery;
import com.softeer.golroom.candidate.exception.CandidateErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class AirbnbAccommodationReader implements AccommodationReader {

    private static final String BASE = "https://www.airbnb.co.kr/rooms/";
    private static final String FREE_CANCELLATION = "FREE_CANCELLATION";

    private final HttpPageLoader pageLoader;
    private final ObjectMapper objectMapper;

    @Override
    public Platform platform() {
        return Platform.AIRBNB;
    }

    // 셋 중 유일하게 요청이 세 번이다. HTML 에는 가격도 편의시설도 없다
    @Override
    public ParsedStay read(AccommodationLink link, StayQuery query) {
        String html = pageLoader.load(url(link, query));

        return parse(html,
                graphQl(AirbnbGraphQl.SECTIONS, AirbnbGraphQl.SECTIONS_HASH,
                        sectionsVariables(html)),
                graphQl(AirbnbGraphQl.BOOK_IT, AirbnbGraphQl.BOOK_IT_HASH,
                        bookItVariables(link, query)));
    }

    @Override
    public URI url(AccommodationLink link, StayQuery query) {
        return UriComponentsBuilder.fromUriString(BASE + link.stayId())
                .queryParam("check_in", query.checkIn())
                .queryParam("check_out", query.checkOut())
                .queryParam("adults", query.guests())
                .build(true).toUri();
    }

    // 나머지 둘을 스스로 가져오려면 링크와 조회 조건이 필요하다. read 를 쓴다
    @Override
    public ParsedStay parse(String html) {
        throw new UnsupportedOperationException("에어비앤비는 응답이 셋이라 read 로 읽는다");
    }

    public ParsedStay parse(String html, String sectionsJson, String bookItJson) {
        SchemaOrgStay stay = SchemaOrgStay.from(
                EmbeddedJson.firstLdJsonOfType(objectMapper, html, "VacationRental"));
        JsonNode sections = objectMapper.readTree(sectionsJson);
        JsonNode bookIt = objectMapper.readTree(bookItJson)
                .path("data").path("node").path("pdpPresentation").path("bookIt");

        return new ParsedStay(stay.name(), stay.address(), null,
                stay.latitude(), stay.longitude(), stay.imageUrl(), amenitiesOf(sections),
                List.of(toRoom(stay, sections, bookIt)));
    }

    private ParsedRoom toRoom(SchemaOrgStay stay, JsonNode sections, JsonNode bookIt) {
        boolean available = bookIt.path("availability").path("isAvailable").asBoolean(false);
        String kicker = bookIt.path("availabilityDetailsKicker").asString(null);

        return new ParsedRoom(
                stay.name(),
                stay.name(),
                priceOf(bookIt),
                checkInOutOf(sections),
                new CancellationPolicy(
                        FREE_CANCELLATION.equals(
                                bookIt.path("integratedTip").path("type").asString("")),
                        kicker),
                // 에어비앤비는 방에 붙는 혜택을 주지 않는다
                null,
                !available,
                stay.imageUrl());
    }

    // 할인 중이면 price 대신 discountedPrice 와 originalPrice 로 온다.
    // 둘 다 비어 있으면 그 날짜에 예약이 불가능하다는 뜻이고 파싱 실패가 아니다
    private RoomPrice priceOf(JsonNode bookIt) {
        JsonNode line = bookIt.path("structuredDisplayPrice").path("primaryLine");
        Long total = wonOf(line.path("price"));
        if (total == null) {
            total = wonOf(line.path("discountedPrice"));
        }
        if (total == null) {
            return null;
        }
        // 정가가 총액보다 낮은 짝을 그대로 넘기면 RoomPrice 가 거부해 후보 등록이 통째로 죽는다
        Long original = wonOf(line.path("originalPrice"));
        return new RoomPrice(total, original != null && original >= total ? original : null);
    }

    // "₩300,000" 처럼 통화 기호와 콤마가 든 문자열이다
    private Long wonOf(JsonNode node) {
        String formatted = node.asString(null);
        if (formatted == null || formatted.isBlank()) {
            return null;
        }
        return Long.parseLong(formatted.replaceAll("[^0-9]", ""));
    }

    private List<String> amenitiesOf(JsonNode sections) {
        return sectionOf(sections, "AMENITIES_DEFAULT")
                .path("seeAllAmenitiesGroups").valueStream()
                .flatMap(group -> group.path("amenities").valueStream())
                .map(amenity -> amenity.path("title").asString(null))
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    // 에어비앤비는 "체크인 시간: 오후 3:00~오후 8:00" 처럼 범위를 산문으로 준다.
    // 시각 하나로 줄일 수 없어 문구만 남기고 비교용 시각은 비운다
    private CheckInOut checkInOutOf(JsonNode sections) {
        JsonNode policies = sectionOf(sections, "POLICIES_DEFAULT");
        return new CheckInOut(
                policyText(policies, "체크인 시간"), null,
                policyText(policies, "체크아웃 시간"), null);
    }

    private String policyText(JsonNode policies, String prefix) {
        return policies.path("houseRulesSections").valueStream()
                .flatMap(section -> section.path("items").valueStream())
                .map(item -> item.path("title").asString(""))
                .filter(title -> title.startsWith(prefix))
                .findFirst()
                .orElse(null);
    }

    private JsonNode sectionOf(JsonNode sections, String componentType) {
        return sections.path("data").path("presentation").path("stayProductDetailPage")
                .path("sections").path("sections").valueStream()
                .filter(section ->
                        componentType.equals(section.path("sectionComponentType").asString("")))
                .map(section -> section.path("section"))
                .findFirst()
                .orElse(objectMapper.createObjectNode());
    }

    private String graphQl(String operation, String hash, String variables) {
        return pageLoader.load(AirbnbGraphQl.uri(operation, hash, variables),
                Map.of("X-Airbnb-API-Key", AirbnbGraphQl.API_KEY));
    }

    // 손으로 적으면 persisted query 가 선언한 변수를 빠뜨려 ValidationError 가 난다.
    // 페이지가 자기 변수를 HTML 에 들고 있으므로 그것을 그대로 쓴다
    private String sectionsVariables(String html) {
        String variables = AirbnbPageVariables.staysPdpSections(html);
        if (variables == null) {
            throw new BusinessException(CandidateErrorCode.LINK_READ_FAILED);
        }
        return variables;
    }

    // 열넷 중 하나라도 빠지면 ValidationError 가 나고, 값이 null 인 것도 보내야 한다
    private String bookItVariables(AccommodationLink link, StayQuery query) {
        return """
                {"id":"%s","dateRange":{"startDate":"%s","endDate":"%s"},\
                "guestCounts":{"numberOfAdults":%d},\
                "includePdpMigrationBookItCalendarSheetFragment":true,\
                "includePdpMigrationBookItFloatingFooterFragment":true,\
                "includePdpMigrationBookItNavFragment":true,\
                "includePdpMigrationBookItSidebarFragment":true,\
                "includePdpMigrationCancellationPolicyPickerModalFragment":true,\
                "includeOverviewMerchandisingTipsFragment":false,\
                "includeStaysPdpPriceHeatmapFragment":false,\
                "priceHeatmapDateRange":null,"p3ImpressionId":null,\
                "selectedCancellationPolicyId":null,"causeId":null}"""
                .formatted(AirbnbGraphQl.nodeId(link.stayId()),
                        query.checkIn(), query.checkOut(), query.guests());
    }
}
