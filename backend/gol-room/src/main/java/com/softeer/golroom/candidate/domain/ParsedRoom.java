package com.softeer.golroom.candidate.domain;

// price 가 null 이면 그 날짜에 예약이 불가능하다는 뜻이다. 파싱 실패가 아니다
public record ParsedRoom(
        String externalRoomId,
        String name,
        RoomPrice price,
        CheckInOut checkInOut,
        CancellationPolicy cancellationPolicy,
        boolean soldOut,
        String imageUrl
) {}
