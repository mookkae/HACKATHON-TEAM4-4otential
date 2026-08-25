package com.softeer.golroom.candidate.infrastructure;

import com.softeer.golroom.candidate.exception.CandidateErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// React Server Components 의 flight 스트림을 되돌린다.
// 조각을 이어붙이면 "<id>:<payload>" 줄이 섞인 텍스트가 되고, 그중 일부만 JSON 이다
final class RscFlight {

    private static final Pattern PUSH =
            Pattern.compile("self\\.__next_f\\.push\\(\\[1,(\".*?\")\\]\\)", Pattern.DOTALL);
    private static final Pattern LINE =
            Pattern.compile("^([0-9a-f]+):(.*)$", Pattern.DOTALL);

    static JsonNode findFirstWith(ObjectMapper mapper, String html, String key) {
        for (JsonNode node : parse(mapper, html)) {
            JsonNode found = search(node, key);
            if (found != null) {
                return found;
            }
        }
        throw new BusinessException(CandidateErrorCode.LINK_READ_FAILED);
    }

    private static List<JsonNode> parse(ObjectMapper mapper, String html) {
        StringBuilder buffer = new StringBuilder();
        Matcher pushes = PUSH.matcher(html);
        while (pushes.find()) {
            buffer.append(mapper.readValue(pushes.group(1), String.class));
        }

        List<JsonNode> nodes = new ArrayList<>();
        for (String line : buffer.toString().split("\n")) {
            Matcher matcher = LINE.matcher(line);
            if (!matcher.matches()) {
                continue;
            }
            String payload = matcher.group(2).stripLeading();
            if (payload.isEmpty() || (payload.charAt(0) != '[' && payload.charAt(0) != '{')) {
                continue;
            }
            // JSON 이 아닌 줄이 섞여 있는 것이 정상이다. 실패는 버리고 넘어간다
            try {
                nodes.add(mapper.readTree(payload));
            } catch (RuntimeException ignored) {
                // 다음 줄로
            }
        }
        return nodes;
    }

    // 노드의 위치는 배포마다 바뀐다. [3].stayData 같은 인덱스를 박지 않는다
    private static JsonNode search(JsonNode node, String key) {
        if (node.isObject() && node.has(key)) {
            return node;
        }
        for (JsonNode child : node) {
            JsonNode found = search(child, key);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private RscFlight() {}
}
