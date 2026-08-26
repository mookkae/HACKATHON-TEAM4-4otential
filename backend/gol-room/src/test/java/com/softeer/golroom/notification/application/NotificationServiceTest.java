package com.softeer.golroom.notification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.notification.application.dto.NotificationInfo;
import com.softeer.golroom.notification.application.dto.NotificationPage;
import com.softeer.golroom.notification.domain.Notification;
import com.softeer.golroom.notification.domain.NotificationRepository;
import com.softeer.golroom.notification.domain.NotificationType;
import com.softeer.golroom.notification.exception.NotificationErrorCode;
import com.softeer.golroom.support.IntegrationTestSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DisplayName("NotificationService 테스트")
class NotificationServiceTest extends IntegrationTestSupport {

    private static final long USER_A = 1L;
    private static final long USER_B = 2L;
    private static final String BOARD_CODE = "abc123def456";
    private static final long ACTOR_ID = 99L;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationRepository notificationRepository;

    @DisplayName("커서 없이 조회하면 최신순 첫 페이지를 반환하고, size를 초과하면 hasMore와 nextCursor를 채운다")
    @Test
    void listFirstPageWithoutCursor() {
        // given
        List<Notification> saved = saveNotifications(USER_A, 25);

        // when
        NotificationPage page = notificationService.list(USER_A, null, 20);

        // then
        assertThat(page.notifications()).hasSize(20);
        assertThat(page.hasMore()).isTrue();
        assertThat(page.nextCursor()).isNotBlank();

        List<Long> expectedIds = saved.stream()
                .map(Notification::getId)
                .sorted((a, b) -> Long.compare(b, a))
                .limit(20)
                .toList();
        assertThat(page.notifications()).extracting(NotificationInfo::id)
                .containsExactlyElementsOf(expectedIds);
    }

    @DisplayName("nextCursor로 다음 페이지를 조회하면 이전 페이지와 겹치지 않고 전체를 순회할 수 있다")
    @Test
    void listPaginatesThroughAllNotificationsWithoutOverlap() {
        // given
        List<Notification> saved = saveNotifications(USER_A, 25);

        // when
        List<Long> collectedIds = new ArrayList<>();
        String cursor = null;
        boolean hasMore = true;
        while (hasMore) {
            NotificationPage page = notificationService.list(USER_A, cursor, 10);
            page.notifications().forEach(n -> collectedIds.add(n.id()));
            cursor = page.nextCursor();
            hasMore = page.hasMore();
        }

        // then
        assertThat(collectedIds).hasSize(saved.size());
        assertThat(collectedIds).doesNotHaveDuplicates();
        assertThat(collectedIds).containsExactlyInAnyOrderElementsOf(
                saved.stream().map(Notification::getId).toList());
    }

    @DisplayName("미확인 개수를 정확히 센다")
    @Test
    void unreadCountCountsOnlyUnread() {
        // given
        List<Notification> notifications = saveNotifications(USER_A, 5);
        notifications.get(0).markRead();
        notifications.get(1).markRead();
        notificationRepository.saveAll(notifications);

        // when & then
        assertThat(notificationService.unreadCount(USER_A)).isEqualTo(3);
    }

    @DisplayName("본인의 알림만 읽음 처리할 수 있고, 다른 사용자의 알림이면 NOTIFICATION_NOT_FOUND")
    @Test
    void markReadOnlyOwnNotification() {
        // given
        Notification notification = saveNotifications(USER_A, 1).get(0);

        // when
        notificationService.markRead(USER_A, notification.getId());

        // then
        assertThat(notificationRepository.findById(notification.getId()).orElseThrow().isRead()).isTrue();

        // when & then
        assertThatThrownBy(() -> notificationService.markRead(USER_B, notification.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessage(NotificationErrorCode.NOTIFICATION_NOT_FOUND.message());
    }

    @DisplayName("이미 읽은 알림을 다시 읽음 처리해도 예외 없이 성공한다")
    @Test
    void markReadIsIdempotent() {
        // given
        Notification notification = saveNotifications(USER_A, 1).get(0);
        notificationService.markRead(USER_A, notification.getId());

        // when & then
        notificationService.markRead(USER_A, notification.getId());
        assertThat(notificationRepository.findById(notification.getId()).orElseThrow().isRead()).isTrue();
    }

    @DisplayName("전체 읽음 처리 후 그 사용자의 미확인 개수는 0이다")
    @Test
    void markAllReadClearsUnreadCount() {
        // given
        saveNotifications(USER_A, 5);
        saveNotifications(USER_B, 3);

        // when
        notificationService.markAllRead(USER_A);

        // then
        assertThat(notificationService.unreadCount(USER_A)).isZero();
        assertThat(notificationService.unreadCount(USER_B)).isEqualTo(3);
    }

    private List<Notification> saveNotifications(long recipientId, int count) {
        List<Notification> saved = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            saved.add(notificationRepository.save(Notification.of(
                    recipientId, BOARD_CODE, ACTOR_ID, "액터", NotificationType.MEMBER_JOINED,
                    null, null, UUID.randomUUID().toString())));
        }
        return saved;
    }
}
