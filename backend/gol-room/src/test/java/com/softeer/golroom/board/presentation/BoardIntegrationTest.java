package com.softeer.golroom.board.presentation;

import com.softeer.golroom.candidate.domain.RoomCandidateRepository;
import com.softeer.golroom.support.CandidateFixture;
import com.softeer.golroom.support.IntegrationTestSupport;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 골룸방 생성부터 참여, 결제수단까지 컨트롤러에서 저장소까지
 * <p>
 * 1. 생성
 * 방을 만들면 초대 코드가 나오고 만든 사람이 방장이자 첫 참여자가 된다
 * <p>
 * 2. 참여
 * 초대 링크로 들어온 사람이 닉네임을 정하면 참여자 목록에 함께 잡힌다
 * <p>
 * 3. 중복 참여
 * 같은 사람이 링크를 두 번 눌러도 참여자 수는 늘지 않는다
 * <p>
 * 4. 참여 중인 방 목록
 * 재방문 진입 화면이 쓰는 목록에는 내가 들어간 방만 나온다
 * <p>
 * 5. 없는 코드
 * 링크가 잘못됐으면 404 다
 * <p>
 * 6. 닉네임 중복
 * 후보 카드에 등록자 닉네임만 뜨므로 같은 방에 같은 닉네임이 둘 있으면 안 된다
 * <p>
 * 7. 인원 상한
 * 방을 만들 때 정한 인원을 넘겨 들어올 수 없다
 * <p>
 * 8. 결제수단
 * 방장이 정해둔 값이 참여자에게 그대로 보이고, 참여자가 고치면 방 전체에 반영된다
 * <p>
 * 9. 결제수단 권한
 * 참여하지 않은 사람은 결제수단을 고칠 수 없다
 * <p>
 * 10. 닉네임 변경
 * 이미 참여한 사람이 다른 닉네임으로 다시 들어오면 그 방에서의 닉네임이 바뀐다
 * <p>
 * 11. 지난 날짜
 * 지난 날짜로는 방을 만들 수 없다. 그 방으로는 숙소 가격이 거짓으로 나온다
 */
@DisplayName("골룸방 생성과 참여 통합 테스트")
class BoardIntegrationTest extends IntegrationTestSupport {

    private static final String COOKIE_NAME = "gr_uid";
    // 박아 둔 날짜는 그 날이 지나면 '지난 날짜' 가 되어 방 생성이 막힌다
    private static final LocalDate START = LocalDate.now().plusDays(30);
    private static final LocalDate END = START.plusDays(2);
    private static final String CREATE_BODY = """
            {"name":"경주 먹방팟","startDate":"%s","endDate":"%s","headcount":4}
            """.formatted(START, END);

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RoomCandidateRepository candidateRepository;

    @Test
    @DisplayName("시나리오 1 : 방을 만들면 초대 코드가 나오고 만든 사람이 첫 참여자가 된다")
    void scenario1_CreateBoard() throws Exception {
        // given
        Cookie owner = register("김골룸");

        // when
        MvcResult created = mockMvc.perform(post("/api/boards")
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("경주 먹방팟"))
                .andExpect(jsonPath("$.headcount").value(4))
                .andExpect(jsonPath("$.nights").value(2))
                .andReturn();

        // then : 방장은 따로 참여하지 않아도 참여자 목록에 들어 있다
        String code = readCode(created);
        mockMvc.perform(get("/api/boards/{code}", code).cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.members.length()").value(1))
                .andExpect(jsonPath("$.members[0].nickname").value("김골룸"));
    }

    @Test
    @DisplayName("시나리오 2 : 초대 링크로 들어온 사람이 닉네임을 정하면 참여자 목록에 함께 잡힌다")
    void scenario2_JoinBoard() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = readCode(createBoard(owner));

        // when
        Cookie member = register("김동현");
        join(code, member, "동현");

        // then
        mockMvc.perform(get("/api/boards/{code}", code).cookie(member))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members.length()").value(2))
                .andExpect(jsonPath("$.members[1].nickname").value("동현"));
    }

    @Test
    @DisplayName("시나리오 3 : 같은 사람이 두 번 참여해도 참여자 수는 늘지 않는다")
    void scenario3_JoinIsIdempotent() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = readCode(createBoard(owner));
        Cookie member = register("김동현");

        // when : 초대 링크를 두 번 누른 상황
        join(code, member, "동현");
        join(code, member, "동현");

        // then : 두 번째가 실패로 끝나면 화면이 오류를 띄운다. 조용히 성공해야 한다
        mockMvc.perform(get("/api/boards/{code}", code).cookie(member))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members.length()").value(2));
    }

    @Test
    @DisplayName("시나리오 4 : 참여 중인 방 목록에는 내가 들어간 방만 나온다")
    void scenario4_ListJoinedBoards() throws Exception {
        // given : 방장이 방 두 개를 만들고 골룸원은 그중 하나에만 들어간다
        Cookie owner = register("김골룸");
        String joined = readCode(createBoard(owner));
        createBoard(owner);

        Cookie member = register("김동현");
        join(joined, member, "동현");

        // when & then
        mockMvc.perform(get("/api/boards").cookie(member))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].code").value(joined));

        mockMvc.perform(get("/api/boards").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    @DisplayName("시나리오 5 : 없는 초대 코드로는 404 다")
    void scenario5_UnknownCode() throws Exception {
        // given
        Cookie user = register("김골룸");

        // when & then : 링크의 코드 부분이 잘못된 경우다
        mockMvc.perform(get("/api/boards/{code}", "ZZZZZZZZZZZZ").cookie(user))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("BOARD_NOT_FOUND"));
    }

    @Test
    @DisplayName("시나리오 6 : 같은 방에 같은 닉네임으로는 들어올 수 없다")
    void scenario6_RejectsDuplicateNickname() throws Exception {
        // given : 방장이 김골룸 이라는 닉네임을 쓰고 있다
        Cookie owner = register("김골룸");
        String code = readCode(createBoard(owner));
        Cookie other = register("김동현");

        // when & then : 등록자 표시가 누가 누군지 구분되지 않으므로 막는다
        mockMvc.perform(post("/api/boards/{code}/members", code)
                        .cookie(other)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"김골룸\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_NICKNAME"));
    }

    @Test
    @DisplayName("시나리오 7 : 방을 만들 때 정한 인원을 넘겨 들어올 수 없다")
    void scenario7_RejectsOverHeadcount() throws Exception {
        // given : 인원 2명짜리 방에 방장이 이미 한 자리를 쓰고 있다
        Cookie owner = register("김골룸");
        MvcResult created = mockMvc.perform(post("/api/boards")
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"경주 먹방팟","startDate":"%s","endDate":"%s","headcount":2}
                                """.formatted(START, END)))
                .andExpect(status().isCreated())
                .andReturn();
        String code = readCode(created);

        // when : 두 번째 사람까지는 들어온다
        join(code, register("김동현"), "동현");

        // then : 세 번째 사람은 막힌다
        mockMvc.perform(post("/api/boards/{code}/members", code)
                        .cookie(register("이은기"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"은기\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("HEADCOUNT_EXCEEDED"));
    }

    @Test
    @DisplayName("시나리오 8 : 방장이 정한 결제수단이 참여자에게 보이고, 참여자가 고치면 방 전체에 반영된다")
    void scenario8_SharedPaymentMethods() throws Exception {
        // given : 방장이 결제수단 두 개를 정해둔다
        Cookie owner = register("김골룸");
        String code = readCode(createBoard(owner));
        changePaymentMethods(code, owner, "[\"KAKAO_PAY\",\"NOL_MONEY\"]")
                .andExpect(status().isOk());

        // when : 참여자가 들어와 방을 조회한다
        Cookie member = register("김동현");
        join(code, member, "동현")
                // then 1 : 방장이 체크해둔 값이 그대로 보인다
                .andExpect(jsonPath("$.paymentMethods.length()").value(2));

        // when : 참여자가 하나만 남긴다
        changePaymentMethods(code, member, "[\"TOSS_PAY\"]").andExpect(status().isOk());

        // then 2 : 값이 하나뿐이라 방장이 보는 값도 같이 바뀐다
        mockMvc.perform(get("/api/boards/{code}", code).cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentMethods.length()").value(1))
                .andExpect(jsonPath("$.paymentMethods[0]").value("TOSS_PAY"));
    }

    @Test
    @DisplayName("시나리오 9 : 참여하지 않은 사람은 결제수단을 고칠 수 없다")
    void scenario9_RejectsNonMember() throws Exception {
        // given : 방에 들어오지 않은 사람이 링크만 알고 있다
        Cookie owner = register("김골룸");
        String code = readCode(createBoard(owner));
        Cookie outsider = register("김동현");

        // when & then
        changePaymentMethods(code, outsider, "[\"TOSS_PAY\"]")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));
    }

    @Test
    @DisplayName("시나리오 10 : 이미 참여한 사람이 다른 닉네임으로 다시 들어오면 그 방에서의 닉네임이 바뀐다")
    void scenario10_ChangesNicknameOnRejoin() throws Exception {
        // given : 동현 이라는 닉네임으로 참여해 둔 상태
        Cookie owner = register("김골룸");
        String code = readCode(createBoard(owner));
        Cookie member = register("김동현");
        join(code, member, "동현");

        // when : 링크를 다시 열어 다른 닉네임을 친다
        join(code, member, "동현이")
                // then : 참여자 수는 그대로이고 닉네임만 바뀐다
                .andExpect(jsonPath("$.members.length()").value(2))
                .andExpect(jsonPath("$.members[1].nickname").value("동현이"));
    }

    @Test
    @DisplayName("시나리오 11 : 다시 들어와도 방에 이미 있는 닉네임으로는 못 바꾼다")
    void scenario11_RejoinCannotTakeUsedNickname() throws Exception {
        // given : 방장이 김골룸 을 쓰고 있고 다른 사람이 동현 으로 참여했다
        Cookie owner = register("김골룸");
        String code = readCode(createBoard(owner));
        Cookie member = register("김동현");
        join(code, member, "동현");

        // when & then : 방장 닉네임을 가져가려 하면 막는다
        mockMvc.perform(post("/api/boards/{code}/members", code)
                        .cookie(member)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"김골룸\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_NICKNAME"));
    }

    @Test
    @DisplayName("시나리오 11 : 지난 날짜로는 방을 만들 수 없다")
    void scenario11_RejectsPastStartDate() throws Exception {
        // given : 어제 체크인하는 일정
        Cookie owner = register("김골룸");
        String body = """
                {"name":"경주 먹방팟","startDate":"%s","endDate":"%s","headcount":4}
                """.formatted(LocalDate.now().minusDays(1), LocalDate.now().plusDays(1));

        // when & then : 숙소 사이트가 막아둔 달력을 우회하지 못하도록 서버에서도 막는다
        mockMvc.perform(post("/api/boards")
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PAST_START_DATE"));
    }

    @Test
    @DisplayName("시나리오 N : 방장은 일정과 인원을 바꾸고, 참여자는 바꿀 수 없다")
    void scenarioN_ChangeSettings() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = readCode(createBoard(owner));
        Cookie member = register("최화진");
        join(code, member, "최화진");

        // when & then : 방장이 하루 미루고 인원을 늘린다
        mockMvc.perform(put("/api/boards/{code}/settings", code)
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settingsBody(START.plusDays(1), END.plusDays(2), 6)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startDate").value(START.plusDays(1).toString()))
                .andExpect(jsonPath("$.nights").value(3))
                .andExpect(jsonPath("$.headcount").value(6));

        // and : 참여자는 바꿀 수 없다
        mockMvc.perform(put("/api/boards/{code}/settings", code)
                        .cookie(member)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settingsBody(START, END, 6)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_HOST"));

        // and : 이미 둘이 들어와 있어 정원을 한 명으로 줄일 수 없다
        mockMvc.perform(put("/api/boards/{code}/settings", code)
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settingsBody(START.plusDays(1), END.plusDays(2), 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("HEADCOUNT_BELOW_MEMBERS"));
    }

    // 투표 중에 날짜가 바뀌면 이미 던진 표가 무엇에 대한 표였는지 흐려진다.
    // 후보 삭제를 막은 것과 같은 이유다(#39)
    @Test
    @DisplayName("시나리오 N+1 : 투표가 진행 중이면 방 설정을 바꿀 수 없다")
    void scenarioN1_RejectsSettingsChangeWhileVoteOpen() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = readCode(createBoard(owner));
        candidateRepository.save(
                CandidateFixture.candidate(code, "1", "스카이베이호텔 경포", 242_000L, 1L));
        mockMvc.perform(post("/api/boards/{code}/votes", code).cookie(owner))
                .andExpect(status().isCreated());

        // when & then
        mockMvc.perform(put("/api/boards/{code}/settings", code)
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settingsBody(START.plusDays(1), END.plusDays(1), 4)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SETTINGS_LOCKED_BY_VOTE"));
    }

    private String settingsBody(LocalDate start, LocalDate end, int headcount) {
        return """
                {"startDate":"%s","endDate":"%s","headcount":%d}
                """.formatted(start, end, headcount);
    }

    private org.springframework.test.web.servlet.ResultActions join(
            String code, Cookie cookie, String nickname) throws Exception {
        return mockMvc.perform(post("/api/boards/{code}/members", code)
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"" + nickname + "\"}"))
                .andExpect(status().isOk());
    }

    private org.springframework.test.web.servlet.ResultActions changePaymentMethods(
            String code, Cookie cookie, String methodsJson) throws Exception {
        return mockMvc.perform(put("/api/boards/{code}/payment-methods", code)
                .cookie(cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"paymentMethods\":" + methodsJson + "}"));
    }

    private MvcResult createBoard(Cookie cookie) throws Exception {
        return mockMvc.perform(post("/api/boards")
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE_BODY))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private String readCode(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("code").asText();
    }

    private Cookie register(String nickname) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"" + nickname + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return result.getResponse().getCookie(COOKIE_NAME);
    }
}
