package com.softeer.golroom.notification.presentation.response;

import com.softeer.golroom.notification.application.dto.NotificationInfo;
import com.softeer.golroom.notification.domain.NotificationType;
import java.time.LocalDateTime;

public record NotificationResponse(
        Long id,
        String boardCode,
        Long actorId,
        String actorName,
        NotificationType type,
        Long voteId,
        Long candidateId,
        boolean read,
        LocalDateTime createdAt) {

    public static NotificationResponse from(NotificationInfo info) {
        return new NotificationResponse(
                info.id(),
                info.boardCode(),
                info.actorId(),
                info.actorName(),
                info.type(),
                info.voteId(),
                info.candidateId(),
                info.read(),
                info.createdAt());
    }
}
