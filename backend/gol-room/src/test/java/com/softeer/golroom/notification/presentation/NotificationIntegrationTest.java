package com.softeer.golroom.notification.presentation;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.softeer.golroom.notification.domain.Notification;
import com.softeer.golroom.notification.domain.NotificationRepository;
import com.softeer.golroom.notification.domain.NotificationType;
import com.softeer.golroom.support.IntegrationTestSupport;
import com.softeer.golroom.user.domain.User;
import com.softeer.golroom.user.domain.UserRepository;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * 알림 REST API 통합 테스트
 * <p>
 * `me` 쿼리 파라미터로 사용자를 식별하는 {@code VoteIntegrationTest} 패턴을 그대로 쓴다.
 * 픽스처는 {@code NotificationRepository}로 직접 저장한다 (알림 생성 트리거는 Task 4 범위).
 */
@DisplayName("알림 REST API 통합 테스트")
class NotificationIntegrationTest extends IntegrationTestSupport {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Test
    @DisplayName("시나리오 1 : 목록 조회는 200과 올바른 형태의 JSON을 반환한다")
    void scenario1_ListReturnsCorrectShape() throws Exception {
        // given
        User user = userRepository.save(User.of("사용자"));
        Notification notification = notificationRepository.save(Notification.of(
                user.getId(), "abc123def456", 999L, "민수", NotificationType.VOTE_STARTED, 4L, null, UUID.randomUUID().toString()));

        // when & then
        mockMvc.perform(get("/api/notifications").param("me", user.getToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notifications.length()").value(1))
                .andExpect(jsonPath("$.notifications[0].id").value(notification.getId()))
                .andExpect(jsonPath("$.notifications[0].boardCode").value("abc123def456"))
                .andExpect(jsonPath("$.notifications[0].actorId").value(999))
                .andExpect(jsonPath("$.notifications[0].actorName").value("민수"))
                .andExpect(jsonPath("$.notifications[0].type").value("VOTE_STARTED"))
                .andExpect(jsonPath("$.notifications[0].voteId").value(4))
                .andExpect(jsonPath("$.notifications[0].candidateId").doesNotExist())
                .andExpect(jsonPath("$.notifications[0].read").value(false))
                .andExpect(jsonPath("$.notifications[0].createdAt").isNotEmpty())
                .andExpect(jsonPath("$.hasMore").value(false));
    }

    @Test
    @DisplayName("시나리오 2 : 잘못된 형식의 cursor로 조회하면 400이다")
    void scenario2_InvalidCursorReturns400() throws Exception {
        // given
        User user = userRepository.save(User.of("사용자"));

        // when & then : Base64 디코딩부터 실패하는 값
        mockMvc.perform(get("/api/notifications")
                        .param("me", user.getToken())
                        .param("cursor", "!!!not-base64!!!"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    @DisplayName("시나리오 2b : size가 0이거나 범위를 벗어나면 400이다")
    void scenario2b_InvalidSizeReturns400() throws Exception {
        // given
        User user = userRepository.save(User.of("사용자"));

        // when & then : size=0 이면 hasMore=true인데 nextCursor가 없어 더 진행할 수 없는
        // 막다른 페이지가 되므로 아예 막는다
        mockMvc.perform(get("/api/notifications")
                        .param("me", user.getToken())
                        .param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        // when & then : 음수는 PageRequest 생성 자체가 실패하므로 마찬가지로 400이어야 한다
        mockMvc.perform(get("/api/notifications")
                        .param("me", user.getToken())
                        .param("size", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    @DisplayName("시나리오 3 : 미확인 개수를 조회한다")
    void scenario3_UnreadCount() throws Exception {
        // given
        User user = userRepository.save(User.of("사용자"));
        notificationRepository.save(Notification.of(
                user.getId(), "abc123def456", 999L, "민수", NotificationType.MEMBER_JOINED, null, null,
                UUID.randomUUID().toString()));
        notificationRepository.save(Notification.of(
                user.getId(), "abc123def456", 999L, "민수", NotificationType.CANDIDATE_ADDED, null, 7L,
                UUID.randomUUID().toString()));

        // when & then
        mockMvc.perform(get("/api/notifications/unread-count").param("me", user.getToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2));
    }

    @Test
    @DisplayName("시나리오 4 : 개별 읽음 처리는 204이고, 이후 조회하면 read가 true다")
    void scenario4_MarkReadThenRefetch() throws Exception {
        // given
        User user = userRepository.save(User.of("사용자"));
        Notification notification = notificationRepository.save(Notification.of(
                user.getId(), "abc123def456", 999L, "민수", NotificationType.VOTE_ENDED, 4L, null,
                UUID.randomUUID().toString()));

        // when
        mockMvc.perform(patch("/api/notifications/{id}/read", notification.getId())
                        .param("me", user.getToken()))
                .andExpect(status().isNoContent());

        // then
        mockMvc.perform(get("/api/notifications").param("me", user.getToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notifications[0].read").value(true));
    }

    @Test
    @DisplayName("시나리오 5 : 다른 사용자의 알림을 읽음 처리하면 404다")
    void scenario5_MarkReadOfOtherUsersNotificationReturns404() throws Exception {
        // given
        User owner = userRepository.save(User.of("주인"));
        User stranger = userRepository.save(User.of("타인"));
        Notification notification = notificationRepository.save(Notification.of(
                owner.getId(), "abc123def456", 999L, "민수", NotificationType.VOTE_ENDED, 4L, null,
                UUID.randomUUID().toString()));

        // when & then
        mockMvc.perform(patch("/api/notifications/{id}/read", notification.getId())
                        .param("me", stranger.getToken()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOTIFICATION_NOT_FOUND"));
    }

    @Test
    @DisplayName("시나리오 6 : 전체 읽음 처리 후 미확인 개수는 0이다")
    void scenario6_MarkAllReadThenUnreadCountIsZero() throws Exception {
        // given
        User user = userRepository.save(User.of("사용자"));
        notificationRepository.save(Notification.of(
                user.getId(), "abc123def456", 999L, "민수", NotificationType.MEMBER_JOINED, null, null,
                UUID.randomUUID().toString()));
        notificationRepository.save(Notification.of(
                user.getId(), "abc123def456", 999L, "민수", NotificationType.CANDIDATE_ADDED, null, 7L,
                UUID.randomUUID().toString()));

        // when
        mockMvc.perform(patch("/api/notifications/read-all").param("me", user.getToken()))
                .andExpect(status().isNoContent());

        // then
        mockMvc.perform(get("/api/notifications/unread-count").param("me", user.getToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));
    }
}
