package com.softeer.golroom.notification.application;

import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.common.exception.CommonErrorCode;
import com.softeer.golroom.notification.application.dto.NotificationInfo;
import com.softeer.golroom.notification.application.dto.NotificationPage;
import com.softeer.golroom.notification.domain.Notification;
import com.softeer.golroom.notification.domain.NotificationRepository;
import com.softeer.golroom.notification.exception.NotificationErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationService {

    private static final String CURSOR_DELIMITER = "_";
    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 100;

    private final NotificationRepository notificationRepository;

    public NotificationPage list(Long userId, String cursor, int size) {
        if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE) {
            throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
        }
        Pageable pageable = PageRequest.of(0, size + 1);

        List<Notification> fetched = (cursor == null || cursor.isBlank())
                ? notificationRepository.findByRecipientIdOrderByCreatedAtDescIdDesc(userId, pageable)
                : findAfterCursor(userId, cursor, pageable);

        boolean hasMore = fetched.size() > size;
        List<Notification> page = hasMore ? fetched.subList(0, size) : fetched;

        List<NotificationInfo> notifications = page.stream()
                .map(NotificationInfo::from)
                .toList();

        String nextCursor = page.isEmpty() ? null : encodeCursor(page.get(page.size() - 1));

        return new NotificationPage(notifications, nextCursor, hasMore);
    }

    public long unreadCount(Long userId) {
        return notificationRepository.countByRecipientIdAndReadAtIsNull(userId);
    }

    @Transactional
    public void markRead(Long userId, Long notificationId) {
        Notification notification = notificationRepository.findByIdAndRecipientId(notificationId, userId)
                .orElseThrow(() -> new BusinessException(NotificationErrorCode.NOTIFICATION_NOT_FOUND));
        notification.markRead();
    }

    @Transactional
    public void markAllRead(Long userId) {
        List<Notification> unread = notificationRepository.findByRecipientIdAndReadAtIsNull(userId);
        unread.forEach(Notification::markRead);
    }

    private List<Notification> findAfterCursor(Long userId, String cursor, Pageable pageable) {
        try {
            String[] parts = decodeCursor(cursor);
            LocalDateTime cursorCreatedAt = LocalDateTime.parse(parts[0]);
            Long cursorId = Long.valueOf(parts[1]);
            return notificationRepository.findByRecipientIdBeforeCursor(userId, cursorCreatedAt, cursorId, pageable);
        } catch (IllegalArgumentException | DateTimeParseException | ArrayIndexOutOfBoundsException e) {
            throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
        }
    }

    private String encodeCursor(Notification notification) {
        String raw = notification.getCreatedAt() + CURSOR_DELIMITER + notification.getId();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    private String[] decodeCursor(String cursor) {
        String decoded = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
        return decoded.split(CURSOR_DELIMITER, 2);
    }
}
