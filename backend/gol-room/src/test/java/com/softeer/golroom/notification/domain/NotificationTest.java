package com.softeer.golroom.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NotificationTest {

    private Notification createNotification() {
        return Notification.of(
                1L, "abc123def456", 3L, "민수",
                NotificationType.MEMBER_JOINED,
                null, null, "event-id-1");
    }

    @DisplayName("생성 직후에는 읽지 않은 상태다")
    @Test
    void createdNotificationIsUnread() {
        // given & when
        Notification notification = createNotification();

        // then
        assertThat(notification.getReadAt()).isNull();
        assertThat(notification.isRead()).isFalse();
    }

    @DisplayName("읽음 처리하면 읽은 시각이 채워진다")
    @Test
    void markReadFillsReadAt() {
        // given
        Notification notification = createNotification();

        // when
        notification.markRead();

        // then
        assertThat(notification.getReadAt()).isNotNull();
        assertThat(notification.isRead()).isTrue();
    }

    @DisplayName("읽음 처리는 멱등이다 - 두 번 호출해도 최초 읽은 시각이 유지된다")
    @Test
    void markReadIsIdempotent() {
        // given
        Notification notification = createNotification();
        notification.markRead();
        LocalDateTime firstReadAt = notification.getReadAt();

        // when
        notification.markRead();

        // then
        assertThat(notification.getReadAt()).isEqualTo(firstReadAt);
    }
}
