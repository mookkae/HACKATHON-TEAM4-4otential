package com.softeer.golroom.candidate.presentation;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.softeer.golroom.candidate.infrastructure.FixturePageLoader;
import com.softeer.golroom.support.IntegrationTestSupport;
import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * 방 설정이 바뀐 뒤 후보 가격을 다시 확인하는 흐름
 * <p>
 * 1. 다시 확인
 * 예전 기준 카드만 다시 읽고, 갱신한 수와 남은 수를 돌려준다
 * <p>
 * 2. 읽지 못한 카드
 * 숙소 사이트가 응답하지 않으면 값을 건드리지 않고 예전 기준으로 남긴다
 * <p>
 * 3. 권한
 * 방장이 아니면 다시 확인할 수 없다
 * <p>
 * 4. 사라진 방
 * 바뀐 일정에 팔지 않는 방이 섞여 있어도 같은 숙소의 나머지 방은 갱신된다
 */
@DisplayName("후보 가격 다시 확인 통합 테스트")
@Import(FixturePageLoader.Config.class)
class CandidateRefreshIntegrationTest extends IntegrationTestSupport {

    private static final String COOKIE_NAME = "gr_uid";
    private static final String YEOGI_URL = "https://www.yeogi.com/domestic-accommodations/49688";
    private static final String CREATE_BODY = """
            {"name":"강릉팟","startDate":"2026-09-06","endDate":"2026-09-11","headcount":4}
            """;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FixturePageLoader pageLoader;

    @BeforeEach
    void resetLoader() {
        pageLoader.reset();
    }

    @Test
    @DisplayName("시나리오 1 : 예전 기준 카드만 다시 읽고 건수를 돌려준다")
    void scenario1_RefreshesStaleOnly() throws Exception {
        // given : 후보를 올린 뒤 일정을 하루 미룬다
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        registerFirstRoom(owner, code);
        changeSettings(owner, code, "2026-09-07", "2026-09-11");

        // when
        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshed").value(1))
                .andExpect(jsonPath("$.remaining").value(0));

        // then : 카드가 지금 기준으로 바뀐다
        mockMvc.perform(get("/api/boards/" + code + "/candidates").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates[0].stale").value(false))
                // then : 링크도 새 날짜로 다시 만들어진다
                .andExpect(jsonPath("$.candidates[0].linkUrl")
                        .value(org.hamcrest.Matchers.containsString("checkIn=2026-09-07")));
    }

    // 숙소 사이트가 응답하지 않을 때 카드가 최신인 척하면 사용자가 틀린 가격으로 결정한다
    @Test
    @DisplayName("시나리오 2 : 읽지 못한 카드는 값이 그대로고 여전히 예전 기준이다")
    void scenario2_KeepsValuesWhenReadFails() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        registerFirstRoom(owner, code);
        changeSettings(owner, code, "2026-09-07", "2026-09-11");
        pageLoader.failNextReads();

        // when
        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshed").value(0))
                .andExpect(jsonPath("$.remaining").value(1));

        // then : 다음에 다시 눌렀을 때 또 대상이 되어야 하므로 기준도 값도 그대로다
        mockMvc.perform(get("/api/boards/" + code + "/candidates").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates[0].stale").value(true))
                .andExpect(jsonPath("$.candidates[0].linkUrl")
                        .value(org.hamcrest.Matchers.containsString("checkIn=2026-09-06")));
    }

    @Test
    @DisplayName("시나리오 3 : 방장이 아니면 가격을 다시 확인할 수 없다")
    void scenario3_OnlyHostCanRefresh() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        Cookie member = register("최화진");
        join(member, code, "최화진");

        // when & then
        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(member))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_HOST"));
    }

    // 재현된 사실: 같은 숙소 두 장 중 한 장이 바뀐 기준의 방 목록에서 빠지자
    // 팔고 있는 나머지 한 장까지 갱신되지 않고 refreshed 0 만 돌아왔다
    @Test
    @DisplayName("시나리오 4 : 한 방이 사라져도 같은 숙소의 나머지 방은 갱신된다")
    void scenario4_RefreshesSiblingsWhenOneRoomGone() throws Exception {
        // given : 같은 숙소에서 두 방을 담고 일정을 하루 미룬다
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        registerTwoRooms(owner, code);
        changeSettings(owner, code, "2026-09-07", "2026-09-11");
        pageLoader.dropFirstRoom();

        // when
        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshed").value(2))
                .andExpect(jsonPath("$.remaining").value(0));

        // then : 두 장 모두 지금 기준이 된다
        mockMvc.perform(get("/api/boards/" + code + "/candidates").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates[?(@.stale == true)]").isEmpty())
                // then : 목록에서 빠진 방은 예약 마감이 되고, 예전 기준 가격이 남지 않는다
                .andExpect(jsonPath("$.candidates[?(@.availability == 'SOLD_OUT')]").isNotEmpty())
                .andExpect(jsonPath("$.candidates[?(@.availability == 'SOLD_OUT')].totalWon")
                        .value(org.hamcrest.Matchers.contains(org.hamcrest.Matchers.nullValue())))
                // then : 팔고 있는 방은 새 날짜로 다시 읽힌다
                .andExpect(jsonPath("$.candidates[?(@.availability == 'AVAILABLE')].linkUrl")
                        .value(org.hamcrest.Matchers.contains(
                                org.hamcrest.Matchers.containsString("checkIn=2026-09-07"))));
    }

    private void registerTwoRooms(Cookie cookie, String code) throws Exception {
        List<String> roomIds = previewRoomIds(cookie, code);

        mockMvc.perform(post("/api/boards/" + code + "/candidates")
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"%s","roomIds":["%s","%s"]}
                                """.formatted(YEOGI_URL, roomIds.get(0), roomIds.get(1))))
                .andExpect(status().isCreated());
    }

    private List<String> previewRoomIds(Cookie cookie, String code) throws Exception {
        MvcResult preview = mockMvc.perform(post("/api/boards/" + code + "/candidates/preview")
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + YEOGI_URL + "\"}"))
                .andExpect(status().isOk())
                .andReturn();

        List<String> roomIds = new ArrayList<>();
        for (JsonNode room : objectMapper.readTree(preview.getResponse().getContentAsString())
                .get("rooms")) {
            roomIds.add(room.get("externalRoomId").asString());
        }
        return roomIds;
    }

    private void changeSettings(Cookie cookie, String code, String start, String end)
            throws Exception {
        mockMvc.perform(put("/api/boards/" + code + "/settings")
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"startDate":"%s","endDate":"%s","headcount":4}
                                """.formatted(start, end)))
                .andExpect(status().isOk());
    }

    private long registerFirstRoom(Cookie cookie, String code) throws Exception {
        String roomId = previewRoomIds(cookie, code).getFirst();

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
