package com.softeer.golroom.board.domain;

// 순서가 곧 화면에 나오는 순서다. paymentMethods 를 LinkedHashSet 으로 다루는 이유와 같이,
// 목록이 요청마다 뒤섞이지 않도록 디자인에 그려진 차례를 그대로 둔다
public enum PaymentMethod {

    // 간편결제
    KAKAO_PAY,
    NAVER_PAY,
    TOSS_PAY,

    // 신용/체크카드
    KB_CARD,
    SHINHAN_CARD,
    HANA_CARD,
    HYUNDAI_CARD,
    BC_CARD,
    NH_CARD,
    WOORI_CARD,
    // 은행이 아니라 그 은행이 발급한 체크카드다. 간편결제의 TOSS_PAY 와 다른 값이다
    KAKAO_BANK_CARD,
    TOSS_BANK_CARD,
    K_BANK_CARD
}
