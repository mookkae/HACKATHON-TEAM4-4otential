package com.softeer.golroom.candidate.infrastructure;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

// 숙소 페이지 HTML 이 자기가 보낼 GraphQL 변수를 그대로 들고 있다.
// 손으로 적으면 persisted query 가 선언한 변수를 빠뜨려 ValidationError 가 난다
final class AirbnbPageVariables {

    private static final Pattern MARKER = Pattern.compile("StaysPdpSections:\\{");
    // 페이지는 첫 화면에 필요한 조각만 켜서 보낸다. 우리는 편의시설과 이용 정책도 필요하다
    private static final Pattern DISABLED_FRAGMENT =
            Pattern.compile("(\"include[A-Za-z]+\":)false");

    static String staysPdpSections(String html) {
        Matcher matcher = MARKER.matcher(html);
        if (!matcher.find()) {
            return null;
        }
        String escaped = html.substring(matcher.end() - 1);
        String json = escaped.replace("\\\\\"", "\"").replace("\\\"", "\"");

        int depth = 0;
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}' && --depth == 0) {
                return DISABLED_FRAGMENT.matcher(json.substring(0, i + 1)).replaceAll("$1true");
            }
        }
        return null;
    }

    private AirbnbPageVariables() {}
}
