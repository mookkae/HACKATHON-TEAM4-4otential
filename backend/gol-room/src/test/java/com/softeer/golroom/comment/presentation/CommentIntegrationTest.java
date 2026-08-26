package com.softeer.golroom.comment.presentation;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

/**
 * 숙소 후보에 남기는 코멘트
 * <p>
 * 후보를 저장하는 곳과 코멘트가 후보를 찾는 곳이 달라서, 후보를 등록해도 코멘트 쪽에서는
 * 늘 "이 골룸방에 없는 숙소 후보입니다" 가 돌아왔다 (#39). 그 연결을 여기서 확인한다
 * <p>
 * 1. 작성과 조회
 * 참여자가 남긴 코멘트가 그 후보에 붙고, 방에서 쓰는 닉네임으로 보인다
 * <p>
 * 2. 지워진 후보
 * 새 코멘트는 거절되고, 지우기 전에 남긴 코멘트는 그대로 읽힌다
 * <p>
 * 3. 참여자 확인
 * 초대 코드를 알아도 참여하지 않았으면 코멘트를 남길 수 없다
 * <p>
 * 4. 없는 후보
 * 다른 골룸방의 후보 id 를 넣으면 이 방에 없는 후보로 거절된다
 */
@DisplayName("숙소 후보 코멘트 통합 테스트")
class CommentIntegrationTest extends IntegrationTestSupport {

    private static final String COOKIE_NAME = "gr_uid";
    private static final String CREATE_BODY = """
            {"name":"강릉팟","startDate":"%s","endDate":"%s","headcount":4}
            """.formatted(LocalDate.now().plusDays(30), LocalDate.now().plusDays(32));

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RoomCandidateRepository candidateRepository;

    @Test
    @DisplayName("시나리오 1 : 참여자가 남긴 코멘트가 후보에 붙어 읽힌다")
    void scenario1_WritesAndReadsComment() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        Long candidateId = seed(code, "1");

        // when
        mockMvc.perform(post(commentsPath(code, candidateId))
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"여기 조식이 좋대요\"}"))
                .andExpect(status().isCreated());

        // then : 작성자는 전역 닉네임이 아니라 이 방에서 쓰는 닉네임으로 보인다
        mockMvc.perform(get(commentsPath(code, candidateId)).cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nickname").value("김골룸"))
                .andExpect(jsonPath("$[0].content").value("여기 조식이 좋대요"))
                .andExpect(jsonPath("$[0].mine").value(true));

        // then : 후보 카드에 코멘트 수가 실린다
        mockMvc.perform(get("/api/boards/" + code + "/candidates").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates[0].commentCount").value(1));
    }

    @Test
    @DisplayName("시나리오 2 : 지워진 후보에 새 코멘트는 거절되고 남아 있던 코멘트는 읽힌다")
    void scenario2_RejectsNewCommentOnDeletedCandidate() throws Exception {
        // given : 지우기 전에 코멘트를 하나 남겨 둔다
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        Long candidateId = seed(code, "1");
        mockMvc.perform(post(commentsPath(code, candidateId))
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"지우기 전에 남긴 말\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/boards/" + code + "/candidates/" + candidateId).cookie(owner))
                .andExpect(status().isNoContent());

        // when & then : 흐린 카드에는 입력창이 없지만 서버도 같은 규칙을 갖는다
        mockMvc.perform(post(commentsPath(code, candidateId))
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"지운 뒤에 쓰는 말\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CANDIDATE_DELETED"));

        // then : 남아 있던 코멘트는 그대로 읽힌다
        mockMvc.perform(get(commentsPath(code, candidateId)).cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].content").value("지우기 전에 남긴 말"));
    }

    // #38 : 같은 검사가 세 군데에 흩어져 있어 한 곳을 빠뜨렸다. 이제 BoardService 한 곳이다
    @Test
    @DisplayName("시나리오 3 : 참여하지 않은 사람은 코멘트를 남길 수 없다")
    void scenario3_RejectsNonMember() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        Long candidateId = seed(code, "1");
        Cookie stranger = register("남남");

        // when & then
        mockMvc.perform(post(commentsPath(code, candidateId))
                        .cookie(stranger)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"끼어들기\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));
    }

    // 다른 방 후보의 id 를 넣어 남의 방 후보에 코멘트를 남기지 못한다
    @Test
    @DisplayName("시나리오 4 : 다른 골룸방의 후보에는 코멘트를 남길 수 없다")
    void scenario4_RejectsCandidateFromAnotherBoard() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        String otherCode = createBoard(register("옆방장"));
        Long otherCandidateId = seed(otherCode, "1");

        // when & then
        mockMvc.perform(post(commentsPath(code, otherCandidateId))
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"남의 방 후보\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CANDIDATE_NOT_FOUND"));
    }

    private String commentsPath(String code, Long candidateId) {
        return "/api/boards/" + code + "/candidates/" + candidateId + "/comments";
    }

    // 링크를 읽는 과정은 LinkCandidateIntegrationTest 가 맡는다. 여기서는 후보가 있다는 사실만 필요하다
    private Long seed(String code, String roomId) {
        return candidateRepository.save(
                CandidateFixture.candidate(code, roomId, "스카이베이호텔 경포", 242_000L, 1L)).getId();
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
}
