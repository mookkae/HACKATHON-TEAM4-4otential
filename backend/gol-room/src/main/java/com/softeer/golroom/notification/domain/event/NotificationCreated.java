package com.softeer.golroom.notification.domain.event;

import com.softeer.golroom.notification.domain.NotificationType;
import java.time.LocalDateTime;

public record NotificationCreated(Long notificationId, Long recipientId, String boardCode, NotificationType type,
                                   Long actorId, String actorName, Long voteId, Long candidateId,
                                   LocalDateTime occurredAt) {}
