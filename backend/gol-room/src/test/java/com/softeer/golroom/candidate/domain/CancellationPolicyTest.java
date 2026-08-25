package com.softeer.golroom.candidate.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CancellationPolicyTest {

    // 여기어때와 에어비앤비는 마감 날짜가 든 문구를 함께 준다. 그대로 보여주는 것이 가장 정확하다
    @DisplayName("플랫폼이 준 문구가 있으면 그대로 보여준다")
    @Test
    void showsPlatformTextWhenGiven() {
        // given & when
        CancellationPolicy policy = new CancellationPolicy(true, "무료취소 - 9월 3일 23:59까지");

        // then
        assertThat(policy.displayText()).isEqualTo("무료취소 - 9월 3일 23:59까지");
    }

    // 야놀자는 다박 조회에서 취소 문구를 아예 주지 않고 무료취소 여부만 준다.
    // 그때 카드의 취소정책 줄을 비워두면 "취소 불가" 처럼 읽힌다
    @DisplayName("문구가 없으면 무료취소 여부로 표시 문구를 만든다")
    @Test
    void derivesTextFromFlag() {
        // given & when & then
        assertThat(new CancellationPolicy(true, null).displayText()).isEqualTo("무료취소");
        assertThat(new CancellationPolicy(false, null).displayText()).isEqualTo("무료취소 불가");
    }
}
