package com.softeer.golroom.notification.presentation.response;

import com.softeer.golroom.notification.application.dto.NotificationPage;
import java.util.List;

public record NotificationPageResponse(
        List<NotificationResponse> notifications,
        String nextCursor,
        boolean hasMore) {

    public static NotificationPageResponse from(NotificationPage page) {
        List<NotificationResponse> notifications = page.notifications().stream()
                .map(NotificationResponse::from)
                .toList();
        return new NotificationPageResponse(notifications, page.nextCursor(), page.hasMore());
    }
}
