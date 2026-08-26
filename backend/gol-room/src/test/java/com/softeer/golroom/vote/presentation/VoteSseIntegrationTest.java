package com.softeer.golroom.vote.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.BoardRepository;
import com.softeer.golroom.infrastructure.candidate.Candidate;
import com.softeer.golroom.infrastructure.candidate.CandidateRepository;
import com.softeer.golroom.support.IntegrationTestSupport;
import com.softeer.golroom.vote.presentation.response.VoteResponse;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

/**
 * 투표 SSE 구독 통합 테스트.
 * <p>
 * SseEmitter의 {@code initialize(Handler)}는 패키지 전용이라 테스트 코드에서 직접 후킹할 수 없다.
 * 대신 실제 {@code GET /api/votes/{voteId}/stream}을 MockMvc 비동기 요청으로 구독한 뒤,
 * 같은 스레드에서 캐스팅·마감 REST 호출을 실행해 (AFTER_COMMIT 리스너는 커밋과 같은 스레드에서
 * 동기적으로 실행된다) 구독 중인 응답 버퍼에 실제로 스냅샷이 쓰여지는지 확인한다.
 */
@DisplayName("투표 SSE 실시간 전달 통합 테스트")
class VoteSseIntegrationTest extends IntegrationTestSupport {

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BoardRepository boardRepository;

    @Autowired
    private CandidateRepository candidateRepository;

    @DisplayName("구독 중 캐스팅이 커밋되면 갱신된 스냅샷을 수신한다")
    @Test
    void subscriberReceivesSnapshotAfterCast() throws Exception {
        // given
        String hostToken = registerToken("방장");
        String code = createBoard(hostToken);
        Long candidateId = registerCandidate(code, "라마다 앙코르 경주", 156000, "https://a");
        String guestToken = registerToken("게스트");
        join(code, guestToken, "게스트");
        Long voteId = openVote(code, hostToken);

        // when : 게스트가 스트림을 구독한다
        MvcResult subscription = mockMvc.perform(get("/api/votes/{voteId}/stream", voteId)
                        .param("me", guestToken))
                .andExpect(request().asyncStarted())
                .andReturn();

        // and : 게스트가 캐스팅한다 (VoteService.cast 가 실제로 커밋된다)
        mockMvc.perform(post("/api/votes/{voteId}/casts", voteId)
                        .param("me", guestToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\":" + candidateId + "}"))
                .andExpect(status().isOk());

        // then : 구독 중인 스트림에 커밋 후 스냅샷이 도착한다
        VoteResponse snapshot = lastSnapshot(subscription);
        assertThat(snapshot.voteId()).isEqualTo(voteId);
        assertThat(snapshot.candidates()).hasSize(1);
        assertThat(snapshot.candidates().get(0).voteCount()).isEqualTo(1);
    }

    @DisplayName("구독 중 마감이 커밋되면 shareCode와 winners가 포함된 스냅샷을 수신한다")
    @Test
    void subscriberReceivesFinalSnapshotWithShareCodeAfterClose() throws Exception {
        // given
        String hostToken = registerToken("방장");
        String code = createBoard(hostToken);
        Long candidateId = registerCandidate(code, "라마다 앙코르 경주", 156000, "https://a");
        Long voteId = openVote(code, hostToken);

        mockMvc.perform(post("/api/votes/{voteId}/casts", voteId)
                        .param("me", hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\":" + candidateId + "}"))
                .andExpect(status().isOk());

        // when : 방장이 스트림을 구독한다
        MvcResult subscription = mockMvc.perform(get("/api/votes/{voteId}/stream", voteId)
                        .param("me", hostToken))
                .andExpect(request().asyncStarted())
                .andReturn();

        // and : 방장이 마감한다
        mockMvc.perform(post("/api/votes/{voteId}/close", voteId)
                        .param("me", hostToken))
                .andExpect(status().isOk());

        // then : 구독 중인 스트림에 shareCode/winners가 포함된 최종 스냅샷이 도착한다
        VoteResponse snapshot = lastSnapshot(subscription);
        assertThat(snapshot.status().name()).isEqualTo("CLOSED");
        assertThat(snapshot.shareCode()).isNotBlank();
        assertThat(snapshot.winners()).hasSize(1);
        assertThat(snapshot.winners().get(0).candidateId()).isEqualTo(candidateId);
    }

    @DisplayName("골룸방 참여자가 아니면 SSE 구독을 할 수 없다")
    @Test
    void nonMemberCannotSubscribe() throws Exception {
        // given
        String hostToken = registerToken("방장");
        String code = createBoard(hostToken);
        registerCandidate(code, "라마다", 156000, "https://a");
        Long voteId = openVote(code, hostToken);
        String outsiderToken = registerToken("외부인");

        // when & then
        mockMvc.perform(get("/api/votes/{voteId}/stream", voteId).param("me", outsiderToken))
                .andExpect(status().isForbidden());
    }

    private VoteResponse lastSnapshot(MvcResult subscription) throws Exception {
        String content = subscription.getResponse().getContentAsString();
        String[] blocks = content.split("\n\n");
        for (int i = blocks.length - 1; i >= 0; i--) {
            String block = blocks[i];
            if (!block.contains("vote-snapshot")) {
                continue;
            }
            for (String line : block.split("\n")) {
                if (line.startsWith("data:")) {
                    return objectMapper.readValue(line.substring("data:".length()), VoteResponse.class);
                }
            }
        }
        throw new AssertionError("vote-snapshot 이벤트를 찾지 못했다. 원본 내용: " + content);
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
        // 박아 둔 날짜는 그 날이 지나면 '지난 날짜' 가 되어 방 생성이 막힌다
        String createBoardBody = """
                {"name":"경주 먹방팟","startDate":"%s","endDate":"%s","headcount":4}
                """.formatted(LocalDate.now().plusDays(30), LocalDate.now().plusDays(32));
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
