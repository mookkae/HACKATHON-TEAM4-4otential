package com.softeer.golroom.candidate.presentation.response;

import com.softeer.golroom.candidate.application.dto.PreviewInfo;
import com.softeer.golroom.candidate.domain.Platform;
import java.util.List;

public record PreviewResponse(
        Platform platform,
        String stayName,
        String address,
        String locationDescription,
        String imageUrl,
        List<String> amenities,
        List<PreviewInfo.PreviewRoomInfo> rooms
) {
    public static PreviewResponse from(PreviewInfo info) {
        return new PreviewResponse(info.platform(), info.stayName(), info.address(),
                info.locationDescription(), info.imageUrl(), info.amenities(), info.rooms());
    }
}
