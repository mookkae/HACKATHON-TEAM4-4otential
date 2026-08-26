package com.softeer.golroom.vote.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.BoardRepository;
import com.softeer.golroom.infrastructure.candidate.Candidate;
import com.softeer.golroom.infrastructure.candidate.CandidateRepository;
import com.softeer.golroom.support.IntegrationTestSupport;
import java.util.List;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * 골룸방 개설부터 투표 재개까지 설계문서(vote-share-design.md §15) 완료 조건이
 * 끝에서 끝까지 끊김 없이 이어지는지 검증하는 시나리오 테스트.
 * <p>
 * {@code VoteIntegrationTest}가 이미 다룬 권한·거부 케이스(방장 아님, 비참여자 등)는
 * 여기서 다시 다루지 않는다. 이 테스트는 정상 흐름 하나에 집중한다.
 * <p>
 * 골룸방 생성 → 참여자 2명 참여 → 후보 픽스처 저장 → 방장 투표 생성 →
 * 참여자들이 서로 다른 후보에 캐스팅해 동률 형성 → 방장 마감(공유 코드·공동 1위 확인) →
 * 공유 코드로 비로그인 조회(원본 링크 포함) → 같은 골룸방에서 재투표 생성.
 */
@DisplayName("투표 전체 흐름 회귀 테스트")
class VoteLifecycleIntegrationTest extends IntegrationTestSupport {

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
    @DisplayName("골룸방 개설부터 동률 마감, 공유 조회, 재투표까지 정상 흐름이 끊김 없이 이어진다")
    void fullLifecycleFromBoardCreationToRevote() throws Exception {
        // 1. 골룸방 생성 (방장)
        String hostToken = registerToken("방장");
        String code = createBoard(hostToken);

        // 2. 참여자 2명 이상 참여
        String guest1Token = registerToken("참여자1");
        String guest2Token = registerToken("참여자2");
        join(code, guest1Token, "참여자1");
        join(code, guest2Token, "참여자2");

        // 3. 후보 등록 (테스트 픽스처로 직접 저장, #23 아직 없음)
        Long candidateAId = registerCandidate(code, "라마다 앙코르 경주", 156000, "https://a");
        Long candidateBId = registerCandidate(code, "경주 힐튼", 172000, "https://b");

        // 4. 방장이 투표 생성
        MvcResult created = mockMvc.perform(post("/api/boards/{code}/votes", code)
                        .param("me", hostToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn();
        Long firstVoteId = readLong(created, "voteId");

        // 5. 참여자들이 서로 다른 후보에 캐스팅해 동률을 만든다
        mockMvc.perform(post("/api/votes/{voteId}/casts", firstVoteId)
                        .param("me", guest1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\":" + candidateAId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.votedCount").value(1));

        mockMvc.perform(post("/api/votes/{voteId}/casts", firstVoteId)
                        .param("me", guest2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\":" + candidateBId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.votedCount").value(2))
                .andExpect(jsonPath("$.participantCount").value(3));

        // 6. 방장이 마감 → shareCode 발급, 공동 1위(winners) 확인
        MvcResult closed = mockMvc.perform(post("/api/votes/{voteId}/close", firstVoteId)
                        .param("me", hostToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.shareCode").isNotEmpty())
                .andExpect(jsonPath("$.winners.length()").value(2))
                .andReturn();

        JsonNode closedBody = objectMapper.readTree(closed.getResponse().getContentAsString());
        String shareCode = closedBody.get("shareCode").asText();
        List<Long> winnerIds = List.of(
                closedBody.get("winners").get(0).get("candidateId").asLong(),
                closedBody.get("winners").get(1).get("candidateId").asLong());
        assertThat(winnerIds).containsExactlyInAnyOrder(candidateAId, candidateBId);

        // 7. 공유 코드로 비로그인 조회 → 원본 링크(originalUrl) 포함 확인
        MvcResult shared = mockMvc.perform(get("/api/votes/share/{shareCode}", shareCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.voteId").value(firstVoteId))
                .andExpect(jsonPath("$.winners.length()").value(2))
                .andReturn();

        JsonNode sharedBody = objectMapper.readTree(shared.getResponse().getContentAsString());
        List<String> originalUrls = List.of(
                sharedBody.get("winners").get(0).get("originalUrl").asText(),
                sharedBody.get("winners").get(1).get("originalUrl").asText());
        assertThat(originalUrls).containsExactlyInAnyOrder("https://a", "https://b");

        // 8. 같은 골룸방에서 재투표(새 Vote) 생성 성공
        MvcResult reopened = mockMvc.perform(post("/api/boards/{code}/votes", code)
                        .param("me", hostToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn();
        Long secondVoteId = readLong(reopened, "voteId");
        assertThat(secondVoteId).isNotEqualTo(firstVoteId);
    }

    private Long readLong(MvcResult result, String field) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString()).get(field).asLong();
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
