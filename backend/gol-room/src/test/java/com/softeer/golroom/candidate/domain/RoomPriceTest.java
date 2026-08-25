package com.softeer.golroom.candidate.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RoomPriceTest {

    // 야놀자가 같은 응답에서 promotionLabel 로 "52%" 를 함께 내려준다.
    // 우리 계산이 그 값과 어긋나면 카드와 원본 사이트가 다른 숫자를 말하게 된다
    @DisplayName("정가가 있으면 할인율을 내림해서 계산한다")
    @Test
    void calculatesDiscountRate() {
        // given & when
        RoomPrice price = new RoomPrice(637_400L, 1_341_100L);

        // then
        assertThat(price.discountRate()).isEqualTo(52);
    }

    // 야놀자 5박 픽스처에서는 요금제 24개 중 12개가 정가 없이 온다.
    // 이때 0% 로 표시하면 "할인 없음"이 아니라 "할인율 0" 이라는 다른 뜻이 된다
    @DisplayName("정가가 없으면 할인율도 없다")
    @Test
    void hasNoDiscountRateWithoutOriginal() {
        // given & when
        RoomPrice price = new RoomPrice(637_400L, null);

        // then
        assertThat(price.discountRate()).isNull();
    }

    // 여기어때의 strikePrice 는 1박 기준으로 내려오는 경우가 있어,
    // 다박 총액과 그대로 짝지으면 정가가 판매가보다 낮은 카드가 만들어진다.
    // 파서가 이 짝을 걸러내야 한다는 사실을 타입이 강제한다
    // 야놀자에는 정가와 판매가가 같은 요금제가 있다. 이때 0 을 내보내면
    // 카드에 "0% 할인" 배지가 붙는다. 할인이 없는 것과 0 퍼센트 할인은 다르다
    @DisplayName("정가와 판매가가 같으면 할인율이 없다")
    @Test
    void hasNoDiscountRateWhenNotDiscounted() {
        // given & when
        RoomPrice price = new RoomPrice(660_000L, 660_000L);

        // then
        assertThat(price.discountRate()).isNull();
    }

    @DisplayName("정가가 총액보다 낮으면 만들 수 없다")
    @Test
    void rejectsOriginalBelowTotal() {
        // when & then
        assertThatThrownBy(() -> new RoomPrice(637_400L, 550_000L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @DisplayName("총액이 없거나 음수면 만들 수 없다")
    @Test
    void rejectsMissingOrNegativeTotal() {
        // when & then
        assertThatThrownBy(() -> new RoomPrice(null, 1_000L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RoomPrice(-1L, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
