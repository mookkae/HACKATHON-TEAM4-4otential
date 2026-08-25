package com.softeer.golroom.candidate.domain;

// 규칙이 없는 순수 운반체라 application/dto 가 제자리지만 domain 에 둔다.
// RoomCandidate.fromLink 가 이것을 받기 때문에, 옮기면 domain 이 application 을 import 하게 된다.
// 풀어서 인자로 넘기면 fromLink 가 열네 개짜리가 되어 더 나쁘다
// price 가 null 이면 그 날짜에 예약이 불가능하다는 뜻이다. 파싱 실패가 아니다
public record ParsedRoom(
        String externalRoomId,
        String name,
        RoomPrice price,
        CheckInOut checkInOut,
        CancellationPolicy cancellationPolicy,
        String benefit,
        boolean soldOut,
        String imageUrl
) {
}
