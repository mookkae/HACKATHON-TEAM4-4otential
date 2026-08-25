package com.softeer.golroom.candidate.domain;

import com.softeer.golroom.candidate.exception.CandidateErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// 붙여넣은 URL 에는 검색 화면에서 따라온 날짜와 추적 파라미터가 늘 붙어 있다.
// 그 값들을 떼어내고 플랫폼과 숙소 id 만 남겨야 같은 방이 같은 후보로 잡힌다
public record AccommodationLink(Platform platform, String stayId) {

    private static final List<Rule> RULES = List.of(
            new Rule(Platform.YANOLJA,
                    Pattern.compile("^(www\\.)?nol\\.yanolja\\.com$"),
                    Pattern.compile("^/stay/domestic/(\\d+)$")),
            new Rule(Platform.YEOGI,
                    Pattern.compile("^(www\\.)?(yeogi\\.com|goodchoice\\.kr)$"),
                    Pattern.compile("^/domestic-accommodations/(\\d+)$")),
            new Rule(Platform.AIRBNB,
                    Pattern.compile("^(www\\.)?airbnb\\.(com|co\\.kr)$"),
                    Pattern.compile("^/rooms/(\\d+)$")));

    public static AccommodationLink parse(String rawUrl) {
        URI uri = toUri(rawUrl);
        // 호스트는 대소문자를 가리지 않는다. URI 는 원문을 그대로 두므로 여기서 낮춘다
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        String path = uri.getPath() == null ? "" : uri.getPath();

        for (Rule rule : RULES) {
            if (!rule.host.matcher(host).matches()) {
                continue;
            }
            Matcher matcher = rule.path.matcher(path);
            if (matcher.matches()) {
                return new AccommodationLink(rule.platform, matcher.group(1));
            }
        }
        throw new BusinessException(CandidateErrorCode.UNSUPPORTED_LINK);
    }

    private static URI toUri(String rawUrl) {
        if (rawUrl == null) {
            throw new BusinessException(CandidateErrorCode.UNSUPPORTED_LINK);
        }
        try {
            return new URI(rawUrl.trim());
        } catch (URISyntaxException exception) {
            throw new BusinessException(CandidateErrorCode.UNSUPPORTED_LINK);
        }
    }

    private record Rule(Platform platform, Pattern host, Pattern path) {}
}
