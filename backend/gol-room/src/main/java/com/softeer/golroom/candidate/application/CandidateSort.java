package com.softeer.golroom.candidate.application;

import org.springframework.data.domain.Sort;

// 화면이 고르는 정렬 기준이다. 컬럼 이름을 그대로 받으면 클라이언트가 아무 컬럼으로나 정렬할 수 있어
// 미리 정해둔 값만 받는다
public enum CandidateSort {

    LATEST(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))),

    // 가격을 읽지 못한 후보를 앞에 두면 "가격 낮은 순" 첫 장이 가격 없는 카드가 된다
    PRICE_LOW(Sort.by(Sort.Order.asc("price.totalWon").nullsLast(), Sort.Order.desc("id")));

    // 정렬 키가 같은 후보가 있으면 페이지마다 순서가 달라져 넘길 때 한 장이 빠지고 다른 한 장이 두 번 나온다.
    // id 를 마지막 키로 붙여 순서를 고정한다

    // 지워진 후보와 매진된 후보도 목록에 흐리게 남는다(#39). 어떤 정렬을 골라도 고를 수 없는 카드가
    // 앞에 오지 않도록 1순위 키로 못박는다. 지워진 것이 매진보다 더 뒤다 — availability() 와 같은 우선순위다
    private static final Sort DIMMED_LAST =
            Sort.by(Sort.Order.asc("deleted"), Sort.Order.asc("soldOut"));

    private final Sort sort;

    CandidateSort(Sort sort) {
        this.sort = sort;
    }

    public Sort sort() {
        return DIMMED_LAST.and(sort);
    }
}
