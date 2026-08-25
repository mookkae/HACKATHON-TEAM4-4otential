package com.softeer.golroom.candidate.infrastructure;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

// 오퍼레이션 이름과 해시가 짝이 맞아야 한다. 이름을 틀리면 400 이 오고,
// include 플래그를 하나도 켜지 않으면 200 에 빈 응답이 조용히 온다.
// 해시가 배포마다 바뀌면 숙소 페이지가 참조하는 JS 번들에서
// name:'<오퍼레이션>',type:'query',operationId:'<64자 hex>' 를 다시 뽑아 갈아끼운다
final class AirbnbGraphQl {

    static final String API_KEY = "d306zoyjsyarp7ifhu67rjxn52tv0t20";

    static final String SECTIONS = "StaysPdpSections";
    static final String SECTIONS_HASH =
            "de723d49c641bdf7234e8bb8e910b387227afe4da7ce8d558a8732e88fdbc491";

    static final String BOOK_IT = "StaysPdpBookItQuery";
    static final String BOOK_IT_HASH =
            "7b6fa7bdf73c62d259ebc78d432ad9023175aa492c2f8c65fb98a0c36c91c030";

    // 숫자 id 를 그대로 넣으면 빈 응답이 온다
    static String nodeId(String listingId) {
        return Base64.getEncoder()
                .encodeToString(("DemandStayListing:" + listingId).getBytes(StandardCharsets.UTF_8));
    }

    // variables 와 extensions 는 JSON 이라 중괄호와 따옴표가 들어 있다.
    // UriComponentsBuilder 는 인코딩 전에 URI 를 파싱해서 터지므로 직접 인코딩한다
    static URI uri(String operation, String hash, String variables) {
        String extensions =
                "{\"persistedQuery\":{\"version\":1,\"sha256Hash\":\"" + hash + "\"}}";
        return URI.create("https://www.airbnb.co.kr/api/v3/" + operation + "/" + hash
                + "?operationName=" + operation
                + "&locale=ko&currency=KRW"
                + "&variables=" + encode(variables)
                + "&extensions=" + encode(extensions));
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private AirbnbGraphQl() {}
}
