package com.softeer.golroom.vote.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.softeer.golroom.candidate.domain.RoomCandidateRepository;
import com.softeer.golroom.support.CandidateFixture;
import com.softeer.golroom.support.IntegrationTestSupport;
import com.softeer.golroom.user.application.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

class VoteBoardSseIntegrationTest extends IntegrationTestSupport {

    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserService userService;
    @Autowired private RoomCandidateRepository candidateRepository;

    // VoteSnapshotChanged 는 create·cast·close 모든 투표 액션에서 발행되므로,
    // 투표 시작도 그 신호 하나로 board 구독자에게 전달된다 (VoteStarted 는 알림 발행 전용이다)
    @Test
    void memberReceivesVoteRefreshSignalWhenVoteStarts() throws Exception {
        String token = registerToken("방장");
        String code = createBoard(token);
        Long userId = userService.identify(token).id();
        candidateRepository.save(
                CandidateFixture.candidate(code, "room-1", "테스트 숙소", 100_000L, userId));

        MvcResult subscription = mockMvc.perform(get("/api/boards/{code}/votes/stream", code)
                        .param("me", token))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(post("/api/boards/{code}/votes", code).param("me", token))
                .andExpect(status().isCreated());

        assertThat(subscription.getResponse().getContentAsString()).contains("event:vote-updated");
    }

    private String createBoard(String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/boards")
                        .param("me", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"SSE 투표 방\",\"startDate\":\"2026-09-10\",\"endDate\":\"2026-09-12\",\"headcount\":2}"))
                .andExpect(status().isCreated()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("code").asText();
    }

    private String registerToken(String nickname) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"" + nickname + "\"}"))
                .andExpect(status().isCreated()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
}
