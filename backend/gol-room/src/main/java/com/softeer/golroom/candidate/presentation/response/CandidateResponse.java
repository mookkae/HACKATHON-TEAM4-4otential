package com.softeer.golroom.candidate.presentation.response;

import com.softeer.golroom.candidate.application.dto.CandidateInfo;
import com.softeer.golroom.candidate.domain.CandidateAvailability;
import com.softeer.golroom.candidate.domain.Platform;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public record CandidateResponse(
        Long id,
        Platform platform,
        String stayName,
        String roomName,
        String address,
        String locationDescription,
        Double latitude,
        Double longitude,
        String imageUrl,
        String linkUrl,
        Long totalWon,
        Long originalWon,
        Integer discountRate,
        String checkInText,
        LocalTime checkInFrom,
        String checkOutText,
        LocalTime checkOutUntil,
        boolean freeCancellation,
        String cancelPolicy,
        List<String> amenities,
        String benefit,
        boolean soldOut,
        boolean deleted,
        CandidateAvailability availability,
        boolean stale,
        RegistrantResponse registrant,
        LocalDateTime registeredAt,
        LocalDateTime checkedAt,
        long commentCount
) {
    public static CandidateResponse from(CandidateInfo info) {
        return new CandidateResponse(
                info.id(), info.platform(), info.stayName(), info.roomName(),
                info.address(), info.locationDescription(), info.latitude(), info.longitude(),
                info.imageUrl(), info.linkUrl(),
                info.totalWon(), info.originalWon(), info.discountRate(),
                info.checkInText(), info.checkInFrom(),
                info.checkOutText(), info.checkOutUntil(),
                info.freeCancellation(), info.cancelPolicy(),
                info.amenities(), info.benefit(), info.soldOut(),
                info.deleted(), info.availability(), info.stale(),
                new RegistrantResponse(info.registrant().userId(), info.registrant().nickname()),
                info.registeredAt(), info.checkedAt(), info.commentCount());
    }

    public record RegistrantResponse(Long userId, String nickname) {}
}
