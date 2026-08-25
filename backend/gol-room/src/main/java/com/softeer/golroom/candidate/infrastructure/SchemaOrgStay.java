package com.softeer.golroom.candidate.infrastructure;

import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;

// 세 플랫폼이 모두 숙소 정보를 schema.org 형태로 준다.
// 야놀자는 stayData.googleStructuredData 로, 나머지 둘은 ld+json 으로 줄 뿐 키 구성이 같다
record SchemaOrgStay(
        String name,
        String address,
        Double latitude,
        Double longitude,
        String imageUrl,
        List<String> amenities
) {

    static SchemaOrgStay from(JsonNode node) {
        return new SchemaOrgStay(
                node.path("name").asString(null),
                addressOf(node),
                coordinate(node, "latitude"),
                coordinate(node, "longitude"),
                imageOf(node),
                amenitiesOf(node));
    }

    // 여기어때는 PostalAddress 객체로, 야놀자는 문자열 하나로 준다
    private static String addressOf(JsonNode node) {
        JsonNode address = node.path("address");
        if (address.isTextual()) {
            return address.asString();
        }
        return address.path("streetAddress").asString(null);
    }

    // 에어비앤비만 좌표를 geo 안이 아니라 최상위에 둔다
    private static Double coordinate(JsonNode node, String field) {
        JsonNode geo = node.path("geo").path(field);
        JsonNode flat = node.path(field);
        JsonNode found = geo.isNumber() ? geo : flat;
        return found.isNumber() ? found.asDouble() : null;
    }

    // 에어비앤비는 image 가 배열이고 나머지 둘은 문자열이다
    private static String imageOf(JsonNode node) {
        JsonNode image = node.path("image");
        if (image.isArray()) {
            return image.isEmpty() ? null : image.get(0).asString(null);
        }
        return image.asString(null);
    }

    private static List<String> amenitiesOf(JsonNode node) {
        List<String> names = new ArrayList<>();
        for (JsonNode amenity : node.path("amenityFeature")) {
            String name = amenity.path("name").asString(null);
            if (name != null) {
                names.add(name);
            }
        }
        return names;
    }
}
