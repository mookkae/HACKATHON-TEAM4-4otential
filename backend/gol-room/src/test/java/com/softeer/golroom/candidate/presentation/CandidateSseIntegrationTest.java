package com.softeer.golroom.candidate.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.softeer.golroom.board.domain.BoardRepository;
import com.softeer.golroom.candidate.domain.event.CandidateAdded;
import com.softeer.golroom.support.IntegrationTestSupport;
import com.softeer.golroom.user.application.UserService;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

class CandidateSseIntegrationTest extends IntegrationTestSupport {

    @Autowired private ObjectMapper objectMapper;
    @Autowired private BoardRepository boardRepository;
    @Autowired private UserService userService;
    @Autowired private ApplicationEventPublisher eventPublisher;
    @Autowired private PlatformTransactionManager transactionManager;

    @Test
    void memberReceivesCandidateRefreshSignalAfterCandidateAdded() throws Exception {
        String token = registerToken("방장");
        String code = createBoard(token);
        Long boardId = boardRepository.findByCode(code).orElseThrow().getId();
        Long userId = userService.identify(token).id();

        MvcResult subscription = mockMvc.perform(get("/api/boards/{code}/candidates/stream", code)
                        .param("me", token))
                .andExpect(request().asyncStarted())
                .andReturn();

        new TransactionTemplate(transactionManager).executeWithoutResult(ignored -> eventPublisher.publishEvent(
                new CandidateAdded(UUID.randomUUID().toString(), boardId, 1L, userId, "방장", LocalDateTime.now())));

        String content = subscription.getResponse().getContentAsString();
        assertThat(content).contains("event:candidate-updated");
        assertThat(objectMapper.readTree(content.substring(content.indexOf("data:") + 5).trim())
                .get("boardCode").asText()).isEqualTo(code);
    }

    private String createBoard(String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/boards")
                        .param("me", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"SSE 방\",\"startDate\":\"2026-09-10\",\"endDate\":\"2026-09-12\",\"headcount\":2}"))
                .andExpect(status().isCreated()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("code").asText();
    }

    private String registerToken(String nickname) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"" + nickname + "\"}"))
                .andExpect(status().isCreated()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
}
