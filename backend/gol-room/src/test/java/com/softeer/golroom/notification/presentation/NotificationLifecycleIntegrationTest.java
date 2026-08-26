package com.softeer.golroom.notification.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.softeer.golroom.candidate.infrastructure.FixturePageLoader;
import com.softeer.golroom.support.IntegrationTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * 이슈 #29 설계문서(notification-design.md §12) 완료 조건이 끝에서 끝까지 끊김 없이
 * 이어지는지 검증하는 시나리오 테스트.
 * <p>
 * {@code NotificationIntegrationTest}는 이미 픽스처를 직접 저장해 REST 계약(조회·읽음 처리)만
 * 검증했다. 여기서는 실제 원인 이벤트(참여·후보 등록·투표 시작·종료)가 알림을 만들어내는
 * 전체 파이프라인을 하나의 흐름으로 확인한다.
 * <p>
 * 골룸방 생성 → 참여자 참여(MEMBER_JOINED) → 링크로 후보 등록(CANDIDATE_ADDED) →
 * 투표 생성(VOTE_STARTED) → 투표 마감(VOTE_ENDED)
 * → 참여자 입장에서 미확인 개수·개별 읽음·전체 읽음까지.
 */
@DisplayName("알림 전체 흐름 회귀 테스트")
@Import(FixturePageLoader.Config.class)
class NotificationLifecycleIntegrationTest extends IntegrationTestSupport {

    private static final String YEOGI_URL = "https://www.yeogi.com/domestic-accommodations/49688";
    private static final String CREATE_BOARD_BODY = """
            {"name":"경주 먹방팟","startDate":"2026-09-10","endDate":"2026-09-12","headcount":4}
            """;

    @Autowired
    private ObjectMapper objectMapper;


    @Test
    @DisplayName("참여·후보 등록·투표 시작·종료마다 발생자를 제외한 참여자에게 알림이 쌓이고, 조회·읽음 처리가 그대로 이어진다")
    void fullLifecycleFromJoinToReadAll() throws Exception {
        // 1. 방장이 골룸방 생성
        String hostToken = registerToken("방장");
        String code = createBoard(hostToken);

        // 2. 참여자 1명 참여 → 방장에게만 MEMBER_JOINED 알림, 새 참여자 본인은 없음
        String guestToken = registerToken("참여자1");
        join(code, guestToken, "참여자1");

        assertUnreadCount(hostToken, 1);
        assertUnreadCount(guestToken, 0);

        // 3. 방장이 링크로 후보 등록 → 방장 본인 제외, 참여자에게 CANDIDATE_ADDED 알림
        registerCandidate(code, hostToken);

        assertUnreadCount(hostToken, 1);
        assertUnreadCount(guestToken, 1);

        // 4. 방장이 투표 생성 → 방장 제외, 참여자에게 VOTE_STARTED 알림
        MvcResult created = mockMvc.perform(post("/api/boards/{code}/votes", code)
                        .param("me", hostToken))
                .andExpect(status().isCreated())
                .andReturn();
        Long voteId = readLong(created, "voteId");

        assertUnreadCount(hostToken, 1);
        assertUnreadCount(guestToken, 2);

        // 5. 방장이 마감 → 방장 제외, 참여자에게 VOTE_ENDED 알림
        mockMvc.perform(post("/api/votes/{voteId}/close", voteId)
                        .param("me", hostToken))
                .andExpect(status().isOk());

        assertUnreadCount(hostToken, 1);
        assertUnreadCount(guestToken, 3);

        // 6. 참여자 입장에서 목록 조회 : MEMBER_JOINED 알림은 없고(발생자가 본인이라 제외),
        //    CANDIDATE_ADDED, VOTE_STARTED, VOTE_ENDED 3건이 최신순으로 쌓여 있다
        MvcResult listResult = mockMvc.perform(get("/api/notifications").param("me", guestToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notifications.length()").value(3))
                .andExpect(jsonPath("$.notifications[0].type").value("VOTE_ENDED"))
                .andExpect(jsonPath("$.notifications[1].type").value("VOTE_STARTED"))
                .andExpect(jsonPath("$.notifications[2].type").value("CANDIDATE_ADDED"))
                .andReturn();
        JsonNode listBody = objectMapper.readTree(listResult.getResponse().getContentAsString());
        Long voteEndedNotificationId = listBody.get("notifications").get(0).get("id").asLong();

        // 7. 참여자가 그중 하나를 개별 읽음 처리 → 미확인 개수가 1 줄어든다
        mockMvc.perform(patch("/api/notifications/{id}/read", voteEndedNotificationId)
                        .param("me", guestToken))
                .andExpect(status().isNoContent());

        assertUnreadCount(guestToken, 2);

        // 8. 전체 읽음 처리 → 미확인 개수 0
        mockMvc.perform(patch("/api/notifications/read-all").param("me", guestToken))
                .andExpect(status().isNoContent());

        assertUnreadCount(guestToken, 0);

        // 방장 쪽은 계속 MEMBER_JOINED 알림 1건 미확인 상태로 남아 있다 (읽음 처리를 하지 않았으므로)
        assertUnreadCount(hostToken, 1);
    }

    private void assertUnreadCount(String token, long expected) throws Exception {
        mockMvc.perform(get("/api/notifications/unread-count").param("me", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value((int) expected));
    }

    private Long readLong(MvcResult result, String field) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString()).get(field).asLong();
    }

    private String createBoard(String hostToken) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/boards")
                        .param("me", hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE_BOARD_BODY))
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

    private void registerCandidate(String code, String token) throws Exception {
        MvcResult preview = mockMvc.perform(post("/api/boards/{code}/candidates/preview", code)
                        .param("me", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + YEOGI_URL + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String roomId = objectMapper.readTree(preview.getResponse().getContentAsString())
                .get("rooms").get(0).get("externalRoomId").asText();

        mockMvc.perform(post("/api/boards/{code}/candidates", code)
                        .param("me", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"%s","roomIds":["%s"]}
                                """.formatted(YEOGI_URL, roomId)))
                .andExpect(status().isCreated());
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
