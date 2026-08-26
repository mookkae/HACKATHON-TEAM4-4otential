package com.softeer.golroom.candidate.domain;

// 카드를 어떻게 그릴지 정하는 파생 값이다. 저장하는 사실은 deleted 와 soldOut 두 개다
public enum CandidateAvailability {

    AVAILABLE,
    SOLD_OUT,
    DELETED
}
