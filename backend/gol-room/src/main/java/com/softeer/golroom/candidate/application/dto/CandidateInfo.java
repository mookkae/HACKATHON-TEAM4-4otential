package com.softeer.golroom.candidate.application.dto;

import com.softeer.golroom.board.application.dto.BoardInfo;
import com.softeer.golroom.candidate.domain.CandidateAvailability;
import com.softeer.golroom.candidate.domain.CheckInOut;
import com.softeer.golroom.candidate.domain.Platform;
import com.softeer.golroom.candidate.domain.RoomCandidate;
import java.time.LocalDateTime;
import java.util.List;
import java.time.LocalTime;

public record CandidateInfo(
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
        RegistrantInfo registrant,
        LocalDateTime registeredAt,
        LocalDateTime checkedAt,
        long commentCount
) {
    // 방금 만든 후보에는 코멘트가 아직 없다
    public static CandidateInfo of(RoomCandidate candidate, BoardInfo board) {
        return of(candidate, board, 0L);
    }

    // 카드에 뜨는 것은 id 가 아니라 "최화진" 이고, 닉네임은 골룸방마다 다르다
    public static CandidateInfo of(RoomCandidate candidate, BoardInfo board, long commentCount) {
        Long registrantId = candidate.getRegistrantId();
        CheckInOut checkInOut = candidate.getCheckInOut();

        return new CandidateInfo(
                candidate.getId(),
                candidate.getPlatform(),
                candidate.getStayName(),
                candidate.getRoomName(),
                candidate.getAddress(),
                candidate.getLocationDescription(),
                candidate.getLatitude(),
                candidate.getLongitude(),
                candidate.getImageUrl(),
                candidate.getLinkUrl(),
                candidate.getPrice() == null ? null : candidate.getPrice().totalWon(),
                candidate.getPrice() == null ? null : candidate.getPrice().originalWon(),
                candidate.getPrice() == null ? null : candidate.getPrice().discountRate(),
                checkInOut == null ? null : checkInOut.checkInText(),
                checkInOut == null ? null : checkInOut.checkInFrom(),
                checkInOut == null ? null : checkInOut.checkOutText(),
                checkInOut == null ? null : checkInOut.checkOutUntil(),
                candidate.getCancellationPolicy().free(),
                candidate.getCancellationPolicy().displayText(),
                candidate.getAmenities(),
                candidate.getBenefit(),
                candidate.isSoldOut(),
                candidate.isDeleted(),
                candidate.availability(),
                candidate.isStaleFor(board.stayQuery()),
                new RegistrantInfo(registrantId, board.nicknameOf(registrantId)),
                candidate.getCreatedAt(),
                candidate.getCheckedAt(),
                commentCount);
    }

    public record RegistrantInfo(Long userId, String nickname) {}
}
