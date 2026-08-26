package com.softeer.golroom.vote.presentation;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.BoardRepository;
import com.softeer.golroom.infrastructure.candidate.Candidate;
import com.softeer.golroom.infrastructure.candidate.CandidateRepository;
import com.softeer.golroom.support.IntegrationTestSupport;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

/**
 * 투표 생성부터 캐스팅, 마감, 공유 코드 조회까지 REST API 통합 테스트
 * <p>
 * `me` 쿼리 파라미터로 사용자를 식별하는 {@code UserIdentityIntegrationTest} 패턴을 그대로 쓴다.
 * <p>
 * 1. 전체 흐름
 * 방장이 투표를 열고, 참여자가 캐스팅하고, 방장이 마감하면 공유 코드가 나오고 비로그인으로 조회된다
 * <p>
 * 2. 생성·마감 권한
 * 방장이 아닌 사용자는 생성·마감할 수 없다
 * <p>
 * 3. 캐스팅 권한
 * 참여하지 않은 사용자는 캐스팅할 수 없다
 * <p>
 * 4. 없는 투표
 * 존재하지 않는 투표를 조회하면 404 다
 * <p>
 * 5. 잘못된 요청 바디
 * candidateId 가 없으면 400 이다
 */
@DisplayName("투표 REST API 통합 테스트")
class VoteIntegrationTest extends IntegrationTestSupport {

    // 박아 둔 날짜는 그 날이 지나면 '지난 날짜' 가 되어 방 생성이 막힌다
    private static final LocalDate START = LocalDate.now().plusDays(30);
    private static final LocalDate END = START.plusDays(2);
    private static final String CREATE_BOARD_BODY = """
            {"name":"경주 먹방팟","startDate":"%s","endDate":"%s","headcount":4}
            """.formatted(START, END);

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BoardRepository boardRepository;

    @Autowired
    private CandidateRepository candidateRepository;

    @Test
    @DisplayName("시나리오 1 : 방장이 투표를 열고 참여자가 캐스팅한 뒤 마감하면 공유 코드로 비로그인 조회가 된다")
    void scenario1_FullLifecycle() throws Exception {
        // given : 방장이 방을 만들고 후보를 등록한다
        String hostToken = registerToken("방장");
        String code = createBoard(hostToken);
        Long candidateId = registerCandidate(code, "라마다 앙코르 경주", 156000, "https://a");

        // and : 참여자가 골룸방에 참여한다
        String guestToken = registerToken("게스트");
        join(code, guestToken, "게스트");

        // when : 방장이 투표를 연다
        MvcResult created = mockMvc.perform(post("/api/boards/{code}/votes", code)
                        .param("me", hostToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn();
        Long voteId = objectMapper.readTree(created.getResponse().getContentAsString())
                .get("voteId").asLong();

        // and : 참여자가 캐스팅한다
        mockMvc.perform(post("/api/votes/{voteId}/casts", voteId)
                        .param("me", guestToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\":" + candidateId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates[0].voteCount").value(1));

        // and : 방장이 마감한다
        MvcResult closed = mockMvc.perform(post("/api/votes/{voteId}/close", voteId)
                        .param("me", hostToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.shareCode").isNotEmpty())
                .andExpect(jsonPath("$.winners.length()").value(1))
                .andReturn();
        String shareCode = objectMapper.readTree(closed.getResponse().getContentAsString())
                .get("shareCode").asText();

        // then : 공유 코드로 비로그인 조회가 된다
        mockMvc.perform(get("/api/votes/share/{shareCode}", shareCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.voteId").value(voteId))
                .andExpect(jsonPath("$.winners.length()").value(1))
                .andExpect(jsonPath("$.winners[0].candidateId").value(candidateId))
                .andExpect(jsonPath("$.winners[0].originalUrl").value("https://a"));
    }

    @Test
    @DisplayName("시나리오 2 : 방장이 아닌 사용자는 투표를 생성할 수 없다")
    void scenario2_OnlyOwnerCanCreate() throws Exception {
        // given
        String hostToken = registerToken("방장");
        String code = createBoard(hostToken);
        registerCandidate(code, "라마다", 156000, "https://a");
        String guestToken = registerToken("게스트");
        join(code, guestToken, "게스트");

        // when & then
        mockMvc.perform(post("/api/boards/{code}/votes", code).param("me", guestToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_HOST"));
    }

    @Test
    @DisplayName("시나리오 3 : 방장이 아닌 사용자는 투표를 마감할 수 없다")
    void scenario3_OnlyOwnerCanClose() throws Exception {
        // given
        String hostToken = registerToken("방장");
        String code = createBoard(hostToken);
        registerCandidate(code, "라마다", 156000, "https://a");
        String guestToken = registerToken("게스트");
        join(code, guestToken, "게스트");
        Long voteId = openVote(code, hostToken);

        // when & then
        mockMvc.perform(post("/api/votes/{voteId}/close", voteId).param("me", guestToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_HOST"));
    }

    @Test
    @DisplayName("시나리오 4 : 골룸방 참여자가 아닌 사용자는 캐스팅할 수 없다")
    void scenario4_NonMemberCannotCast() throws Exception {
        // given
        String hostToken = registerToken("방장");
        String code = createBoard(hostToken);
        Long candidateId = registerCandidate(code, "라마다", 156000, "https://a");
        Long voteId = openVote(code, hostToken);
        String outsiderToken = registerToken("외부인");

        // when & then
        mockMvc.perform(post("/api/votes/{voteId}/casts", voteId)
                        .param("me", outsiderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\":" + candidateId + "}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));
    }

    @Test
    @DisplayName("시나리오 5 : 존재하지 않는 투표를 조회하면 404 다")
    void scenario5_UnknownVote() throws Exception {
        // given
        String hostToken = registerToken("방장");

        // when & then
        mockMvc.perform(get("/api/votes/{voteId}", 999_999L).param("me", hostToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("VOTE_NOT_FOUND"));
    }

    @Test
    @DisplayName("시나리오 6 : candidateId 없이 캐스팅을 요청하면 400 이다")
    void scenario6_InvalidCastRequest() throws Exception {
        // given
        String hostToken = registerToken("방장");
        String code = createBoard(hostToken);
        registerCandidate(code, "라마다", 156000, "https://a");
        Long voteId = openVote(code, hostToken);

        // when & then
        mockMvc.perform(post("/api/votes/{voteId}/casts", voteId)
                        .param("me", hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    private Long openVote(String code, String hostToken) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/boards/{code}/votes", code).param("me", hostToken))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("voteId").asLong();
    }

    private Long registerCandidate(String code, String title, int price, String originalUrl) {
        Board board = boardRepository.findByCode(code).orElseThrow();
        Candidate candidate = candidateRepository.save(Candidate.of(board.getId(), title, price, originalUrl));
        return candidate.getId();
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

    private String registerToken(String nickname) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"" + nickname + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
}
