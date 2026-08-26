package com.softeer.golroom.notification.application.dto;

import com.softeer.golroom.notification.domain.Notification;
import com.softeer.golroom.notification.domain.NotificationType;
import java.time.LocalDateTime;

public record NotificationInfo(
        Long id,
        String boardCode,
        Long actorId,
        String actorName,
        NotificationType type,
        Long voteId,
        Long candidateId,
        boolean read,
        LocalDateTime createdAt) {

    public static NotificationInfo from(Notification notification) {
        return new NotificationInfo(
                notification.getId(),
                notification.getBoardCode(),
                notification.getActorId(),
                notification.getActorName(),
                notification.getType(),
                notification.getVoteId(),
                notification.getCandidateId(),
                notification.isRead(),
                notification.getCreatedAt());
    }
}
