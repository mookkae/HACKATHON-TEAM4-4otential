package com.softeer.golroom.candidate.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.softeer.golroom.common.exception.BusinessException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class AccommodationLinkTest {

    // 실제로 받아본 URL 들이다. 경로 모양이 플랫폼마다 다르고 도메인도 여럿이라
    // 정규식을 손으로 고칠 때 무엇이 깨지는지 여기서 바로 드러난다
    @DisplayName("지원하는 플랫폼의 링크에서 플랫폼과 숙소 id 를 읽어낸다")
    @ParameterizedTest(name = "{0} 은 {1} 의 {2} 번 숙소다")
    @CsvSource({
            "https://nol.yanolja.com/stay/domestic/3000775, YANOLJA, 3000775",
            "https://www.yeogi.com/domestic-accommodations/49688, YEOGI, 49688",
            // 여기어때는 구 도메인이 아직 살아 있어 공유 링크로 섞여 들어온다
            "https://www.goodchoice.kr/domestic-accommodations/49688, YEOGI, 49688",
            "https://www.airbnb.co.kr/rooms/1733000444010971314, AIRBNB, 1733000444010971314",
            "https://www.airbnb.com/rooms/1733000444010971314, AIRBNB, 1733000444010971314",
            // 호스트는 대소문자를 가리지 않는다. 메일이나 문서를 거쳐 오면 대문자로 바뀌어 있기도 하다
            "https://WWW.YEOGI.COM/domestic-accommodations/49688, YEOGI, 49688",
            "https://Nol.Yanolja.com/stay/domestic/3000775, YANOLJA, 3000775"
    })
    void readsPlatformAndStayId(String url, Platform platform, String stayId) {
        // when
        AccommodationLink link = AccommodationLink.parse(url);

        // then
        assertThat(link.platform()).isEqualTo(platform);
        assertThat(link.stayId()).isEqualTo(stayId);
    }

    // 에어비앤비 공유 링크에는 요청마다 달라지는 추적 파라미터가 붙는다.
    // 이 값이 동일성에 끼면 같은 방이 올릴 때마다 새 후보가 된다
    @DisplayName("쿼리 파라미터와 프래그먼트가 달라도 같은 숙소 링크다")
    @Test
    void ignoresQueryAndFragment() {
        // given
        String bare = "https://www.airbnb.co.kr/rooms/1733000444010971314";
        String decorated = bare + "?adults=3&check_in=2026-09-06&source_impression_id=p3_1787661672";

        // when & then
        assertThat(AccommodationLink.parse(decorated)).isEqualTo(AccommodationLink.parse(bare));
    }

    // 야놀자 공유 링크 끝에 붙는 #hash-domestic-rdp-page 는 서버로 전송조차 되지 않는다.
    // 방을 가리키는 값이 아니므로 동일성에서도 빠져야 한다
    @DisplayName("야놀자 해시 프래그먼트는 방을 가리키지 않는다")
    @Test
    void ignoresYanoljaHash() {
        // given
        String bare = "https://nol.yanolja.com/stay/domestic/3000775";
        String hashed = bare + "?verticalCategory=PRODUCT_CATEGORY_KOREA_ACCOMMODATION"
                + "#hash-domestic-rdp-page";

        // when & then
        assertThat(AccommodationLink.parse(hashed)).isEqualTo(AccommodationLink.parse(bare));
    }

    // 붙여넣기는 사용자가 무엇이든 넣을 수 있는 입력이다.
    // 형식 검사가 타입 안에 있어야 서비스 계층이 방어 코드를 갖지 않는다
    @DisplayName("지원하지 않는 링크로는 만들 수 없다")
    @ParameterizedTest(name = "{0} 은 불러올 수 없다")
    @ValueSource(strings = {
            // 아고다는 서버 응답에 숙소 데이터가 없어 이번 범위에서 지원하지 않는다
            "https://www.agoda.com/ko-kr/lotte-hotel-seoul/hotel/seoul-kr.html",
            // 야놀자 도메인이지만 숙소 상세 경로가 아니다
            "https://nol.yanolja.com/leisure/3000775",
            // 숙소 id 자리가 비어 있다
            "https://www.yeogi.com/domestic-accommodations/",
            // 숙소 id 가 숫자가 아니다
            "https://www.airbnb.co.kr/rooms/abc",
            // URL 이 아니다
            "그냥 문자열"
    })
    void rejectsUnsupportedLink(String url) {
        // when & then
        assertThatThrownBy(() -> AccommodationLink.parse(url))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("숙소 링크만 불러올 수 있습니다");
    }
}
