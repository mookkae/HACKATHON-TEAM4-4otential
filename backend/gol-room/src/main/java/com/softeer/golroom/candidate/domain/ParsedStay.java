package com.softeer.golroom.candidate.domain;

import com.softeer.golroom.candidate.exception.CandidateErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import java.util.List;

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

    public ParsedRoom roomOf(String externalRoomId) {
        return rooms.stream()
                .filter(room -> room.externalRoomId().equals(externalRoomId))
                .findFirst()
                .orElseThrow(() -> new BusinessException(CandidateErrorCode.ROOM_NOT_FOUND));
    }
}
