package com.softeer.golroom.candidate.presentation;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.softeer.golroom.candidate.infrastructure.FixturePageLoader;
import com.softeer.golroom.support.IntegrationTestSupport;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

/**
 * 후보 등록부터 투표와 코멘트까지 한 흐름
 * <p>
 * 도메인마다 자기 후보를 심어 검증하면 서로 다른 후보를 보고 있어도 전부 통과한다. 실제로 그래서
 * 후보를 등록해도 투표와 코멘트가 후보를 하나도 못 찾는 상태가 배포 직전까지 남아 있었다 (#39).
 * 여기서는 어느 도메인도 자기 데이터를 심지 않고, 링크로 만든 후보 하나를 끝까지 함께 쓴다
 * <p>
 * 1. 전 구간
 * 후보 등록 → 투표 시작 → 표 던지기 → 코멘트 작성 → 목록 확인이 끊기지 않는다
 */
@DisplayName("후보·투표·코멘트 전 구간 통합 테스트")
@Import(FixturePageLoader.Config.class)
class CandidateFlowIntegrationTest extends IntegrationTestSupport {

    private static final String COOKIE_NAME = "gr_uid";
    private static final String YEOGI_URL = "https://www.yeogi.com/domestic-accommodations/49688";
    private static final String CREATE_BODY = """
            {"name":"강릉팟","startDate":"%s","endDate":"%s","headcount":4}
            """.formatted(LocalDate.now().plusDays(30), LocalDate.now().plusDays(32));

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("시나리오 1 : 등록한 후보로 투표를 열고 표를 던지고 코멘트를 남긴다")
    void scenario1_RegisterThenVoteThenComment() throws Exception {
        // given : 방장과 참여자 한 명
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        Cookie member = register("최화진");
        join(member, code, "최화진");

        // when : 방장이 링크로 후보를 올린다
        long candidateId = registerFirstRoom(owner, code);

        // then : 그 후보로 투표가 열린다 (임시 후보를 보던 때에는 여기서 NO_CANDIDATES 였다)
        MvcResult opened = mockMvc.perform(post("/api/boards/" + code + "/votes").cookie(owner))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.candidates.length()").value(1))
                .andExpect(jsonPath("$.candidates[0].candidate.id").value(candidateId))
                .andExpect(jsonPath("$.candidates[0].candidate.stayName").value("스카이베이호텔 경포"))
                .andReturn();
        long voteId = objectMapper.readTree(opened.getResponse().getContentAsString())
                .get("voteId").asLong();

        // then : 참여자가 그 후보에 표를 던진다
        mockMvc.perform(post("/api/votes/" + voteId + "/casts")
                        .cookie(member)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\":" + candidateId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates[0].voteCount").value(1))
                .andExpect(jsonPath("$.candidates[0].voters[0]").value("최화진"));

        // then : 같은 후보에 코멘트를 남긴다
        mockMvc.perform(post("/api/boards/" + code + "/candidates/" + candidateId + "/comments")
                        .cookie(member)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"여기 좋아요\"}"))
                .andExpect(status().isCreated());

        // then : 목록 카드에 그 코멘트 수가 실린다
        mockMvc.perform(get("/api/boards/" + code + "/candidates").cookie(member))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates[0].id").value(candidateId))
                .andExpect(jsonPath("$.candidates[0].commentCount").value(1))
                .andExpect(jsonPath("$.candidates[0].availability").value("AVAILABLE"));

        // then : 참여자에게는 후보 등록과 투표 시작 알림이 쌓여 있다
        mockMvc.perform(get("/api/notifications/unread-count").cookie(member))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2));
    }

    private long registerFirstRoom(Cookie cookie, String code) throws Exception {
        MvcResult preview = mockMvc.perform(post("/api/boards/" + code + "/candidates/preview")
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + YEOGI_URL + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String roomId = objectMapper.readTree(preview.getResponse().getContentAsString())
                .get("rooms").get(0).get("externalRoomId").asString();

        MvcResult created = mockMvc.perform(post("/api/boards/" + code + "/candidates")
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"%s","roomIds":["%s"]}
                                """.formatted(YEOGI_URL, roomId)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(created.getResponse().getContentAsString())
                .get(0).get("id").asLong();
    }

    private Cookie register(String nickname) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"" + nickname + "\"}"))
                .andReturn();
        return result.getResponse().getCookie(COOKIE_NAME);
    }

    private String createBoard(Cookie cookie) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/boards")
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE_BODY))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("code").asString();
    }

    private void join(Cookie cookie, String code, String nickname) throws Exception {
        mockMvc.perform(post("/api/boards/" + code + "/members")
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"" + nickname + "\"}"))
                .andExpect(status().isOk());
    }
}
