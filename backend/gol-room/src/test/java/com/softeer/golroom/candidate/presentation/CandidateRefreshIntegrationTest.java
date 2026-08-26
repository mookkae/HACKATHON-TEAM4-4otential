package com.softeer.golroom.candidate.presentation;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.softeer.golroom.candidate.infrastructure.FixturePageLoader;
import com.softeer.golroom.support.IntegrationTestSupport;
import com.softeer.golroom.support.MutableClock;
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
 * 방 참여자면 누구나 다시 확인할 수 있고, 참여하지 않은 사람은 할 수 없다
 * <p>
 * 5. 투표 잠금
 * 투표가 열려 있는 동안에는 다시 확인할 수 없다
 * <p>
 * 6. 쿨다운
 * 방 단위로 잠기고, 잠긴 동안에는 숙소 사이트를 읽지 않는다
 * <p>
 * 4. 사라진 방
 * 바뀐 일정에 팔지 않는 방이 섞여 있어도 같은 숙소의 나머지 방은 갱신된다
 */
@DisplayName("후보 가격 다시 확인 통합 테스트")
@Import({FixturePageLoader.Config.class, MutableClock.Config.class})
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

    @Autowired
    private MutableClock clock;

    // 빈은 테스트마다 새로 만들어지지 않는다. 옮겨 둔 시각을 되돌리지 않으면
    // 다음 테스트가 지난 날짜로 방을 만들지 못해 줄줄이 깨진다
    @BeforeEach
    void resetLoader() {
        pageLoader.reset();
        clock.reset();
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

        // then : 다음에 다시 눌렀을 때 또 대상이 되어야 하므로 기준도 값도 그대로다.
        // 확인 시각도 올라가지 않아 화면이 "3일 전 확인" 으로 실패를 드러낸다
        mockMvc.perform(get("/api/boards/" + code + "/candidates").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates[0].stale").value(true))
                .andExpect(jsonPath("$.candidates[0].checkedAt").doesNotExist())
                .andExpect(jsonPath("$.candidates[0].linkUrl")
                        .value(org.hamcrest.Matchers.containsString("checkIn=2026-09-06")));
    }

    // 방값과 예약 현황은 방장만 궁금한 것이 아니다.
    // 요청 수의 상한은 권한이 아니라 방 단위 쿨다운이 맡는다
    @Test
    @DisplayName("시나리오 3 : 골룸원도 다시 확인할 수 있다")
    void scenario3_MemberCanRefresh() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        registerFirstRoom(owner, code);
        Cookie member = register("최화진");
        join(member, code, "최화진");

        // when & then
        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(member))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshed").value(1));
    }

    // 초대 링크만 열어 본 사람에게 열어 주면, 참여하지 않고도
    // 우리 방 이름으로 외부 사이트를 읽게 만들 수 있다
    @Test
    @DisplayName("시나리오 5 : 참여하지 않은 사람은 다시 확인할 수 없다")
    void scenario5_StrangerCannotRefresh() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        Cookie stranger = register("남남");

        // when & then
        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(stranger))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));
    }

    // 후보 삭제와 일정 변경을 투표 중에 막는 것과 같은 이유다 —
    // 표를 던진 근거가 표를 던진 뒤에 바뀌면 안 되는데, 새로고침은 가격 자체를 바꾼다
    @Test
    @DisplayName("시나리오 6 : 투표가 열려 있으면 다시 확인할 수 없다")
    void scenario6_LockedByOpenVote() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        registerFirstRoom(owner, code);
        mockMvc.perform(post("/api/boards/" + code + "/votes").cookie(owner))
                .andExpect(status().isCreated());

        // when & then
        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(owner))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CANDIDATE_LOCKED_BY_VOTE"));
    }

    // 방 사람 넷이 각자 눌러도 숙소 사이트는 한 번만 읽힌다
    @Test
    @DisplayName("시나리오 7 : 쿨다운 안에는 거절하고 사이트를 읽지 않는다")
    void scenario7_RejectsWithinCooldown() throws Exception {
        // given : 방장이 한 번 눌렀다
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        registerFirstRoom(owner, code);
        Cookie member = register("최화진");
        join(member, code, "최화진");
        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(owner))
                .andExpect(status().isOk());

        // when : 사이트를 읽는다면 여기서 읽기 실패가 응답에 드러난다
        pageLoader.failNextReads();

        // then : 쿨다운에서 먼저 막혀 사이트까지 가지 않는다
        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(member))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REFRESH_COOLDOWN"));
    }

    // 거절만 검증하면 영영 잠기는 구현도 통과한다. 열리는 쪽을 함께 못 박는다
    @Test
    @DisplayName("시나리오 8 : 쿨다운이 지나면 다시 읽는다")
    void scenario8_OpensAfterCooldown() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        registerFirstRoom(owner, code);
        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(owner))
                .andExpect(status().isOk());

        // when : 하루 뒤로 옮긴다. 방 일정이 아직 끝나지 않은 날이어야 조회가 막히지 않는다
        clock.moveTo(java.time.LocalDate.of(2026, 9, 2));

        // then
        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshed").value(1));
    }

    // 누르지 않고 들어온 사람도 잠긴 것을 봐야 한다. 없으면 눌러야만 알 수 있다
    @Test
    @DisplayName("시나리오 9 : 목록에 다음 가능 시각과 카드별 확인 시각이 실린다")
    void scenario9_ListCarriesRefreshStatus() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        registerFirstRoom(owner, code);
        Cookie member = register("최화진");
        join(member, code, "최화진");

        // when : 아직 아무도 누르지 않았다
        mockMvc.perform(get("/api/boards/" + code + "/candidates").cookie(member))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextRefreshableAt").doesNotExist())
                .andExpect(jsonPath("$.lastRefreshedBy").doesNotExist())
                .andExpect(jsonPath("$.candidates[0].checkedAt").doesNotExist());

        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(owner))
                .andExpect(status().isOk());

        // then : 누르지 않은 사람의 목록에도 실린다
        mockMvc.perform(get("/api/boards/" + code + "/candidates").cookie(member))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextRefreshableAt").exists())
                .andExpect(jsonPath("$.lastRefreshedBy").value("김골룸"))
                .andExpect(jsonPath("$.candidates[0].checkedAt").exists());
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

    // #110 이 만든 퇴행: 일정을 바꿔 카드가 예전 기준이 됐는데도 대기 시간에 걸려 못 고쳤다
    @Test
    @DisplayName("시나리오 10 : 일정이 바뀌면 대기 시간 안이어도 다시 읽는다")
    void scenario10_AllowsAfterScheduleChanged() throws Exception {
        // given : 새로고침으로 대기 시간을 걸어 둔다
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        registerFirstRoom(owner, code);
        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(owner))
                .andExpect(status().isOk());

        // when : 같은 일정으로는 막힌다
        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(owner))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REFRESH_COOLDOWN"));

        // when : 일정을 바꾼다
        changeSettings(owner, code, "2026-09-07", "2026-09-11");

        // then : 곧바로 통과하고 카드가 새 일정 기준이 된다
        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshed").value(1));
        mockMvc.perform(get("/api/boards/" + code + "/candidates").cookie(owner))
                .andExpect(jsonPath("$.candidates[0].stale").value(false));
    }

    // 바뀐 조건으로 한 번 읽으면 그 조건에는 다시 걸려야 한다
    @Test
    @DisplayName("시나리오 11 : 바뀐 일정으로 한 번 읽으면 다시 대기 시간이 걸린다")
    void scenario11_CooldownAppliesAgain() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        registerFirstRoom(owner, code);
        changeSettings(owner, code, "2026-09-07", "2026-09-11");
        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(owner))
                .andExpect(status().isOk());

        // when & then
        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(owner))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REFRESH_COOLDOWN"));
    }

    // 일정을 바꾸는 것은 방장뿐이지만 틀린 가격은 방 전원이 본다
    @Test
    @DisplayName("시나리오 12 : 일정이 바뀐 뒤에는 골룸원도 다시 읽을 수 있다")
    void scenario12_MemberCanRefreshAfterScheduleChanged() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        registerFirstRoom(owner, code);
        Cookie member = register("최화진");
        join(member, code, "최화진");
        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(owner))
                .andExpect(status().isOk());
        changeSettings(owner, code, "2026-09-07", "2026-09-11");

        // when & then
        mockMvc.perform(post("/api/boards/" + code + "/candidates/refresh").cookie(member))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshed").value(1));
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
