package com.softeer.golroom.notification.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.softeer.golroom.notification.presentation.response.NotificationResponse;
import com.softeer.golroom.support.IntegrationTestSupport;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

/**
 * 알림 SSE 구독 통합 테스트.
 * <p>
 * {@code VoteSseIntegrationTest}와 같은 기법을 쓴다 — 실제 {@code GET /api/notifications/stream}을
 * MockMvc 비동기 요청으로 구독한 뒤, 같은 스레드에서 알림을 유발하는 REST 호출(참여)을 실행해
 * (AFTER_COMMIT 리스너는 커밋과 같은 스레드에서 동기적으로 실행된다) 구독 중인 응답 버퍼에
 * 실제로 알림 스냅샷이 쓰여지는지 확인한다.
 */
@DisplayName("알림 SSE 실시간 전달 통합 테스트")
class NotificationSseIntegrationTest extends IntegrationTestSupport {

    @Autowired
    private ObjectMapper objectMapper;

    @DisplayName("구독 중인 사용자에게 알림이 생성되면 실시간으로 수신한다")
    @Test
    void subscriberReceivesNotificationAfterMemberJoined() throws Exception {
        // given
        String hostToken = registerToken("방장");
        String code = createBoard(hostToken);

        // when : 방장이 알림 스트림을 구독한다
        MvcResult subscription = mockMvc.perform(get("/api/notifications/stream")
                        .param("me", hostToken))
                .andExpect(request().asyncStarted())
                .andReturn();

        // and : 게스트가 참여한다 (BoardService.join 이 MemberJoined 를 실제로 커밋한다)
        String guestToken = registerToken("게스트");
        join(code, guestToken, "게스트");

        // then : 방장의 구독 스트림에 커밋 후 MEMBER_JOINED 알림이 도착한다
        NotificationResponse notification = lastNotification(subscription);
        assertThat(notification.type().name()).isEqualTo("MEMBER_JOINED");
        assertThat(notification.actorName()).isEqualTo("게스트");
        assertThat(notification.read()).isFalse();
    }

    @DisplayName("골룸방과 무관한 사용자의 구독에는 알림이 전달되지 않는다")
    @Test
    void unrelatedSubscriberDoesNotReceiveNotification() throws Exception {
        // given
        String hostToken = registerToken("방장");
        String code = createBoard(hostToken);
        String outsiderToken = registerToken("외부인");

        // when : 방장과 무관한 외부인이 알림 스트림을 구독한다
        MvcResult outsiderSubscription = mockMvc.perform(get("/api/notifications/stream")
                        .param("me", outsiderToken))
                .andExpect(request().asyncStarted())
                .andReturn();

        // and : 게스트가 방에 참여한다 (알림 수신자는 방장뿐이다)
        String guestToken = registerToken("게스트");
        join(code, guestToken, "게스트");

        // then : 외부인의 구독 스트림에는 notification 이벤트가 도착하지 않는다
        String content = outsiderSubscription.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(content).doesNotContain("event:notification").doesNotContain("event: notification");
    }

    private NotificationResponse lastNotification(MvcResult subscription) throws Exception {
        String content = subscription.getResponse().getContentAsString(StandardCharsets.UTF_8);
        String[] blocks = content.split("\n\n");
        for (int i = blocks.length - 1; i >= 0; i--) {
            String block = blocks[i];
            if (!block.contains("notification")) {
                continue;
            }
            for (String line : block.split("\n")) {
                if (line.startsWith("data:")) {
                    return objectMapper.readValue(line.substring("data:".length()), NotificationResponse.class);
                }
            }
        }
        throw new AssertionError("notification 이벤트를 찾지 못했다. 원본 내용: " + content);
    }

    private String createBoard(String hostToken) throws Exception {
        String createBoardBody = """
                {"name":"경주 먹방팟","startDate":"2026-09-10","endDate":"2026-09-12","headcount":4}
                """;
        MvcResult result = mockMvc.perform(post("/api/boards")
                        .param("me", hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBoardBody))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("code").asText();
    }

    private void join(String code, String token, String nickname) throws Exception {
        mockMvc.perform(post("/api/boards/{code}/members", code)
                        .param("me", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"" + nickname + "\"}"))
                .andExpect(status().isOk());
    }

    private String registerToken(String nickname) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"" + nickname + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
}
