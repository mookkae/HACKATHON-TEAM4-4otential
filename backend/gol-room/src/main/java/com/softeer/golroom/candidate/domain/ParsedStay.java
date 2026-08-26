package com.softeer.golroom.candidate.domain;

import com.softeer.golroom.candidate.exception.CandidateErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import java.util.List;
import java.util.Optional;

public record ParsedStay(
        String name,
        String address,
        String locationDescription,
        Double latitude,
        Double longitude,
        String imageUrl,
        List<String> amenities,
        List<ParsedRoom> rooms
) {

    // 조회 기준이 바뀌면 플랫폼이 주는 방 목록 자체가 달라져 담아둔 방이 빠져 있을 수 있다.
    // 다시 읽기에게 그것은 예외가 아니라 정상 경로다
    public Optional<ParsedRoom> findRoom(String externalRoomId) {
        return rooms.stream()
                .filter(room -> room.externalRoomId().equals(externalRoomId))
                .findFirst();
    }

    // 등록은 고른 방이 없으면 성립하지 않으므로 여기서는 던진다
    public ParsedRoom roomOf(String externalRoomId) {
        return findRoom(externalRoomId)
                .orElseThrow(() -> new BusinessException(CandidateErrorCode.ROOM_NOT_FOUND));
    }
}
