package com.softeer.golroom.notification.application.dto;

import java.util.List;

public record NotificationPage(
        List<NotificationInfo> notifications,
        String nextCursor,
        boolean hasMore) {}
