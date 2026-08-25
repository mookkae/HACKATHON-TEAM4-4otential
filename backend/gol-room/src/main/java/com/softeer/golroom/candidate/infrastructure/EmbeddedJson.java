package com.softeer.golroom.candidate.infrastructure;

import com.softeer.golroom.candidate.exception.CandidateErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

final class EmbeddedJson {

    private static final Pattern LD_JSON = Pattern.compile(
            "<script[^>]*type=\"application/ld\\+json\"[^>]*>(.*?)</script>", Pattern.DOTALL);

    static JsonNode scriptById(ObjectMapper mapper, String html, String id) {
        Matcher matcher = Pattern.compile(
                        "<script[^>]*id=\"" + Pattern.quote(id) + "\"[^>]*>(.*?)</script>",
                        Pattern.DOTALL)
                .matcher(html);
        if (!matcher.find()) {
            throw new BusinessException(CandidateErrorCode.LINK_READ_FAILED);
        }
        return mapper.readTree(matcher.group(1));
    }

    static JsonNode firstLdJsonOfType(ObjectMapper mapper, String html, String type) {
        Matcher matcher = LD_JSON.matcher(html);
        while (matcher.find()) {
            JsonNode node = tryRead(mapper, matcher.group(1));
            if (node != null && type.equals(node.path("@type").asString(""))) {
                return node;
            }
        }
        throw new BusinessException(CandidateErrorCode.LINK_READ_FAILED);
    }

    // ld+json 블록에는 우리가 찾는 것 말고도 여러 개가 섞여 있고 깨진 것도 있다
    private static JsonNode tryRead(ObjectMapper mapper, String json) {
        try {
            return mapper.readTree(json);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private EmbeddedJson() {}
}
