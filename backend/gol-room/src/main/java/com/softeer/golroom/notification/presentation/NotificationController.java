package com.softeer.golroom.notification.presentation;

import com.softeer.golroom.notification.application.NotificationService;
import com.softeer.golroom.notification.presentation.response.NotificationPageResponse;
import com.softeer.golroom.notification.presentation.response.UnreadCountResponse;
import com.softeer.golroom.notification.presentation.sse.NotificationRealtimeSender;
import com.softeer.golroom.user.application.dto.UserIdentity;
import com.softeer.golroom.user.presentation.support.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final NotificationRealtimeSender notificationRealtimeSender;

    @GetMapping("/api/notifications")
    public ResponseEntity<NotificationPageResponse> list(
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int size,
            @CurrentUser UserIdentity identity) {
        return ResponseEntity.ok(
                NotificationPageResponse.from(notificationService.list(identity.id(), cursor, size)));
    }

    @GetMapping("/api/notifications/unread-count")
    public ResponseEntity<UnreadCountResponse> unreadCount(@CurrentUser UserIdentity identity) {
        return ResponseEntity.ok(new UnreadCountResponse(notificationService.unreadCount(identity.id())));
    }

    @PatchMapping("/api/notifications/{notificationId}/read")
    public ResponseEntity<Void> markRead(
            @PathVariable Long notificationId, @CurrentUser UserIdentity identity) {
        notificationService.markRead(identity.id(), notificationId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/api/notifications/read-all")
    public ResponseEntity<Void> markAllRead(@CurrentUser UserIdentity identity) {
        notificationService.markAllRead(identity.id());
        return ResponseEntity.noContent().build();
    }

    @GetMapping(value = "/api/notifications/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@CurrentUser UserIdentity identity) {
        return notificationRealtimeSender.subscribe(identity.id());
    }
}
