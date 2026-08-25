package com.softeer.golroom.candidate.application.dto;

import com.softeer.golroom.candidate.domain.AccommodationLink;
import com.softeer.golroom.candidate.domain.ParsedRoom;
import com.softeer.golroom.candidate.domain.ParsedStay;
import com.softeer.golroom.candidate.domain.Platform;
import java.util.List;

public record PreviewInfo(
        Platform platform,
        String stayName,
        String address,
        String locationDescription,
        String imageUrl,
        List<String> amenities,
        List<PreviewRoomInfo> rooms
) {
    public static PreviewInfo of(AccommodationLink link, ParsedStay stay) {
        return new PreviewInfo(link.platform(), stay.name(), stay.address(),
                stay.locationDescription(), stay.imageUrl(), stay.amenities(),
                stay.rooms().stream().map(PreviewRoomInfo::from).toList());
    }

    public record PreviewRoomInfo(
            String externalRoomId,
            String name,
            Long totalWon,
            Long originalWon,
            Integer discountRate,
            String checkInText,
            String checkOutText,
            String cancelPolicy,
            String benefit,
            boolean soldOut,
            String imageUrl
    ) {
        static PreviewRoomInfo from(ParsedRoom room) {
            return new PreviewRoomInfo(
                    room.externalRoomId(),
                    room.name(),
                    room.price() == null ? null : room.price().totalWon(),
                    room.price() == null ? null : room.price().originalWon(),
                    room.price() == null ? null : room.price().discountRate(),
                    room.checkInOut().checkInText(),
                    room.checkInOut().checkOutText(),
                    room.cancellationPolicy().displayText(),
                    room.benefit(),
                    room.soldOut(),
                    room.imageUrl());
        }
    }
}
