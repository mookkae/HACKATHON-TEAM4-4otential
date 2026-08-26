package com.softeer.golroom.candidate.presentation;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.softeer.golroom.candidate.infrastructure.FixturePageLoader;
import com.softeer.golroom.support.IntegrationTestSupport;
import com.softeer.golroom.support.MutableClock;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import java.util.List;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

/**
 * 링크 붙여넣기부터 후보 카드 등록까지
 * <p>
 * HttpPageLoader 만 픽스처로 바꾼다. 실제 파서 셋이 저장된 응답을 상대로 끝까지 돈다
 * <p>
 * 1. 미리보기
 * 여기어때 링크를 넣으면 그 숙소의 방 목록이 뜬다
 * <p>
 * 2. 복수 선택 등록
 * 목록에서 두 방을 고르면 카드가 두 장 생기고 목록에 최신순으로 뜬다
 * <p>
 * 3. 중복 등록
 * 이미 등록된 방을 또 올리면 거절되고 카드는 한 장으로 남는다
 * <p>
 * 4. 등록 권한
 * 골룸방에 들어오지 않은 사람은 미리보기도 등록도 할 수 없다
 * <p>
 * 5. 지원하지 않는 플랫폼
 * 아고다 링크는 400 이고 지원하지 않는 링크임을 알린다
 * <p>
 * 6. 삭제
 * 올린 사람이 지우면 목록에 흐리게 남는다
 * <p>
 * 7. 삭제 권한
 * 올린 사람도 방장도 아니면 지울 수 없다
 * <p>
 * 8. 방이 하나뿐인 링크
 * 에어비앤비는 링크가 방 하나를 가리키므로 고를 것이 하나뿐이다
 * <p>
 * 9. 읽지 못한 항목이 있는 경우
 * 주소나 위치 설명이 비어도 숙소명과 방 이름과 가격이 있으면 카드가 만들어진다
 * <p>
 * 10. 다른 플랫폼의 같은 숙소
 * 플랫폼이 다르면 중복으로 보지 않고 카드를 따로 남긴다
 * <p>
 * 11. 목록 조회 권한
 * 초대 코드를 알아도 참여하지 않았으면 후보 목록을 볼 수 없다
 * <p>
 * 12. 한 요청에 같은 방이 두 번
 * 체크박스를 두 번 눌러 같은 방이 겹쳐 와도 카드는 한 장만 생긴다
 * <p>
 * 13. 여행이 끝난 방
 * 체크아웃이 지나면 후보를 새로 올리거나 지울 수 없고 목록만 남는다
 * <p>
 * 14. 되살리기
 * 지운 숙소를 다시 올리면 새 카드가 아니라 그 카드가 되살아난다
 * <p>
 * 15. 투표 중 삭제
 * 투표가 진행 중이면 후보를 지울 수 없다
 */
@DisplayName("링크 후보 등록 통합 테스트")
@Import({FixturePageLoader.Config.class, MutableClock.Config.class})
class LinkCandidateIntegrationTest extends IntegrationTestSupport {

    private static final String COOKIE_NAME = "gr_uid";
    private static final String CREATE_BODY = """
            {"name":"강릉팟","startDate":"2026-09-06","endDate":"2026-09-11","headcount":4}
            """;
    private static final String YEOGI_URL = "https://www.yeogi.com/domestic-accommodations/49688";
    private static final String YANOLJA_URL = "https://nol.yanolja.com/stay/domestic/3000775";
    private static final String AIRBNB_URL =
            "https://www.airbnb.co.kr/rooms/1733000444010971314";

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MutableClock clock;

    @BeforeEach
    void resetClock() {
        clock.reset();
    }

    @Test
    @DisplayName("시나리오 1 : 여기어때 링크를 넣으면 방 목록이 뜬다")
    void scenario1_PreviewRooms() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);

        // when & then
        mockMvc.perform(post("/api/boards/" + code + "/candidates/preview")
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + YEOGI_URL + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.platform").value("YEOGI"))
                .andExpect(jsonPath("$.stayName").value("스카이베이호텔 경포"))
                .andExpect(jsonPath("$.rooms.length()").value(Matchers.greaterThan(1)))
                .andExpect(jsonPath("$.rooms[0].externalRoomId").isNotEmpty())
                .andExpect(jsonPath("$.rooms[0].totalWon").isNumber())
                // then : 방을 고를 때도 편의시설을 보고 판단한다
                .andExpect(jsonPath("$.amenities").isNotEmpty());
    }

    @Test
    @DisplayName("시나리오 2 : 목록에서 두 방을 고르면 카드가 두 장 생긴다")
    void scenario2_RegisterSelectedRooms() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        List<String> roomIds = previewRoomIds(owner, code);

        // when
        mockMvc.perform(post("/api/boards/" + code + "/candidates")
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"%s","roomIds":["%s","%s"]}
                                """.formatted(YEOGI_URL, roomIds.get(0), roomIds.get(1))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(2));

        // then : 카드에 등록자가 닉네임으로 남는다
        mockMvc.perform(get("/api/boards/" + code + "/candidates").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates.length()").value(2))
                .andExpect(jsonPath("$.candidates[0].platform").value("YEOGI"))
                .andExpect(jsonPath("$.candidates[0].registrant.nickname").value("김골룸"))
                // then : 편의시설과 혜택도 카드에 함께 내려간다
                .andExpect(jsonPath("$.candidates[0].amenities").isNotEmpty())
                .andExpect(jsonPath("$.candidates[0].benefit").isNotEmpty())
                // then : 카드에서 링크를 열면 카드에 적힌 가격과 같은 화면이 떠야 한다
                .andExpect(jsonPath("$.candidates[0].linkUrl").value(
                        Matchers.containsString("checkIn=2026-09-06")));
    }

    // Figma 의 "이미 등록된 숙소입니다" 안내가 이 응답으로 만들어진다.
    // 다른 플랫폼의 같은 숙소는 중복이 아니다. 방 단위로 대응시킬 방법이 없고,
    // 플랫폼 간 가격 차이를 나란히 보여주는 것이 이 기능의 핵심이다
    @Test
    @DisplayName("시나리오 3 : 같은 방을 또 올리면 409 로 거절되고 카드는 한 장뿐이다")
    void scenario3_RejectDuplicateRoom() throws Exception {
        // given
        Cookie owner = register("김골룸");
        Cookie friend = register("이친구");
        String code = createBoard(owner);
        join(friend, code, "이친구");
        String body = """
                {"url":"%s","roomIds":["%s"]}
                """.formatted(YEOGI_URL, previewRoomIds(owner, code).getFirst());
        registerFromLink(owner, code, body);

        // when & then
        mockMvc.perform(post("/api/boards/" + code + "/candidates")
                        .cookie(friend)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_CANDIDATE"));

        // then : 처음 올린 사람이 그대로 등록자로 남는다
        mockMvc.perform(get("/api/boards/" + code + "/candidates").cookie(owner))
                .andExpect(jsonPath("$.candidates.length()").value(1))
                .andExpect(jsonPath("$.candidates[0].registrant.nickname").value("김골룸"))
                // then : 편의시설과 혜택도 카드에 함께 내려간다
                .andExpect(jsonPath("$.candidates[0].amenities").isNotEmpty())
                .andExpect(jsonPath("$.candidates[0].benefit").isNotEmpty());
    }

    @Test
    @DisplayName("시나리오 4 : 골룸방에 들어오지 않은 사람은 후보를 올릴 수 없다")
    void scenario4_RejectNonMember() throws Exception {
        // given
        Cookie owner = register("김골룸");
        Cookie stranger = register("남남");
        String code = createBoard(owner);

        // when & then
        mockMvc.perform(post("/api/boards/" + code + "/candidates/preview")
                        .cookie(stranger)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + YEOGI_URL + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));
    }

    @Test
    @DisplayName("시나리오 5 : 아고다 링크는 400 이고 지원하지 않는 링크임을 알린다")
    void scenario5_RejectUnsupportedPlatform() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);

        // when & then
        mockMvc.perform(post("/api/boards/" + code + "/candidates/preview")
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://www.agoda.com/ko-kr/x/hotel/seoul-kr.html\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_LINK"));
    }

    @Test
    @DisplayName("시나리오 6 : 올린 사람이 지우면 목록에 흐리게 남는다")
    void scenario6_RemoveByRegistrant() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        long candidateId = registerFirstRoom(owner, code);

        // when
        mockMvc.perform(delete("/api/boards/" + code + "/candidates/" + candidateId)
                        .cookie(owner))
                .andExpect(status().isNoContent());

        // then : 지워도 행은 남는다. 표와 코멘트가 그 행을 가리키고 있고, 화면은 흐린 카드로 그린다
        mockMvc.perform(get("/api/boards/" + code + "/candidates").cookie(owner))
                .andExpect(jsonPath("$.candidates.length()").value(1))
                .andExpect(jsonPath("$.candidates[0].availability").value("DELETED"));
    }

    // 방장이 아닌 참여자 둘 중 한 명이 올리고 다른 한 명이 지우려 한다
    @Test
    @DisplayName("시나리오 7 : 올린 사람도 방장도 아니면 지울 수 없다")
    void scenario7_RejectRemovalByOtherMember() throws Exception {
        // given
        Cookie owner = register("김골룸");
        Cookie uploader = register("올린이");
        Cookie other = register("딴사람");
        String code = createBoard(owner);
        join(uploader, code, "올린이");
        join(other, code, "딴사람");
        long candidateId = registerFirstRoom(uploader, code);

        // when & then
        mockMvc.perform(delete("/api/boards/" + code + "/candidates/" + candidateId)
                        .cookie(other))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_REMOVABLE"));
    }

    // 후보에는 등록자 닉네임이 함께 담긴다. 참여하지 않은 사람이 목록을 보면
    // 초대 코드만으로 남의 여행 계획과 참여자 이름을 들여다볼 수 있다
    @Test
    @DisplayName("시나리오 11 : 참여하지 않은 사람은 후보 목록을 볼 수 없다")
    void scenario11_RejectListByNonMember() throws Exception {
        // given
        Cookie owner = register("김골룸");
        Cookie stranger = register("남남");
        String code = createBoard(owner);
        registerFirstRoom(owner, code);

        // when & then
        mockMvc.perform(get("/api/boards/" + code + "/candidates").cookie(stranger))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));
    }

    // 화면에서 막을 수도 있지만 같은 요청 안의 중복은 서버가 걸러 주는 편이 낫다.
    // 이미 등록된 방을 다시 올리는 것(시나리오 3)과는 다른 상황이다
    @Test
    @DisplayName("시나리오 12 : 한 요청에 같은 방이 두 번 와도 카드는 한 장만 생긴다")
    void scenario12_DeduplicatesRoomIdsInOneRequest() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        String roomId = previewRoomIds(owner, code).getFirst();

        // when
        mockMvc.perform(post("/api/boards/" + code + "/candidates")
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"%s","roomIds":["%s","%s"]}
                                """.formatted(YEOGI_URL, roomId, roomId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(1));

        // then
        mockMvc.perform(get("/api/boards/" + code + "/candidates").cookie(owner))
                .andExpect(jsonPath("$.candidates.length()").value(1));
    }

    // 재현된 사실: 방 하나가 목록에서 빠지자 멀쩡한 나머지까지 저장되지 않고 400 만 돌아왔다
    @DisplayName("고른 방 하나가 목록에서 빠져도 나머지는 담긴다")
    @Test
    void registersRemainingRoomsWhenOneRoomMissing() throws Exception {
        // given : 실제로 있는 방 둘과 없는 방 하나를 함께 고른다
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        List<String> roomIds = previewRoomIds(owner, code);

        // when
        mockMvc.perform(post("/api/boards/" + code + "/candidates")
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"%s","roomIds":["%s","%s","999999999"]}
                                """.formatted(YEOGI_URL, roomIds.get(0), roomIds.get(1))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(2));

        // then
        mockMvc.perform(get("/api/boards/" + code + "/candidates").cookie(owner))
                .andExpect(jsonPath("$.candidates.length()").value(2));
    }

    // 하나도 담기지 않았는데 성공이라고 하면 사용자는 담긴 줄 알고 목록을 찾는다
    @DisplayName("고른 방이 전부 목록에 없으면 거절한다")
    @Test
    void rejectsWhenEveryRoomMissing() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);

        // when & then
        mockMvc.perform(post("/api/boards/" + code + "/candidates")
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"%s","roomIds":["999999998","999999999"]}
                                """.formatted(YEOGI_URL)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ROOM_NOT_FOUND"));
    }

    // 지워진 카드가 목록에 흐리게 남아 있으므로, 같은 방을 다시 올리는 것은
    // 새 카드를 만드는 게 아니라 그 카드를 되살리는 일이다
    @Test
    @DisplayName("시나리오 14 : 지워진 후보를 다시 올리면 같은 카드가 되살아난다")
    void scenario14_RestoresDeletedCandidate() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        long candidateId = registerFirstRoom(owner, code);

        mockMvc.perform(delete("/api/boards/" + code + "/candidates/" + candidateId).cookie(owner))
                .andExpect(status().isNoContent());

        // when : 지웠던 방을 그대로 다시 올린다
        mockMvc.perform(post("/api/boards/" + code + "/candidates")
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"%s","roomIds":["%s"]}
                                """.formatted(YEOGI_URL, previewRoomIds(owner, code).getFirst())))
                .andExpect(status().isCreated())
                // then : 새 카드가 아니라 같은 id 가 돌아온다
                .andExpect(jsonPath("$[0].id").value(candidateId))
                .andExpect(jsonPath("$[0].availability").value("AVAILABLE"));

        // then : 카드는 여전히 한 장이다
        mockMvc.perform(get("/api/boards/" + code + "/candidates").cookie(owner))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    // 투표 중에 후보가 사라지면 이미 던진 표가 갈 곳을 잃는다.
    // 화면에는 투표 중 삭제 버튼이 없지만 홈으로 돌아가면 지울 수 있어 서버가 막는다
    @Test
    @DisplayName("시나리오 15 : 투표가 진행 중이면 후보를 지울 수 없다")
    void scenario15_LocksCandidateWhileVoteOpen() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        long candidateId = registerFirstRoom(owner, code);
        mockMvc.perform(post("/api/boards/" + code + "/votes").cookie(owner))
                .andExpect(status().isCreated());

        // when & then
        mockMvc.perform(delete("/api/boards/" + code + "/candidates/" + candidateId).cookie(owner))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CANDIDATE_LOCKED_BY_VOTE"));
    }

    private long registerFirstRoom(Cookie cookie, String code) throws Exception {
        String body = """
                {"url":"%s","roomIds":["%s"]}
                """.formatted(YEOGI_URL, previewRoomIds(cookie, code).getFirst());
        MvcResult result = mockMvc.perform(post("/api/boards/" + code + "/candidates")
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get(0).get("id").asLong();
    }

    private void registerFromLink(Cookie cookie, String code, String body) throws Exception {
        mockMvc.perform(post("/api/boards/" + code + "/candidates")
                .cookie(cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private void join(Cookie cookie, String code, String nickname) throws Exception {
        mockMvc.perform(post("/api/boards/" + code + "/members")
                .cookie(cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nickname\":\"" + nickname + "\"}"));
    }

    @Test
    @DisplayName("시나리오 8·9 : 방이 하나뿐인 링크는 그 방만 나오고, 못 읽은 항목이 있어도 등록된다")
    void scenario8and9_SingleRoomLinkWithMissingFields() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);

        // when : 에어비앤비는 링크가 방 하나를 가리킨다
        MvcResult preview = mockMvc.perform(post("/api/boards/" + code + "/candidates/preview")
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + AIRBNB_URL + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.platform").value("AIRBNB"))
                .andExpect(jsonPath("$.rooms.length()").value(1))
                // then : 에어비앤비는 주소를 주지 않는다
                .andExpect(jsonPath("$.address").doesNotExist())
                .andReturn();

        String roomId = objectMapper.readTree(preview.getResponse().getContentAsString())
                .get("rooms").get(0).get("externalRoomId").asString();

        // then : 주소와 위치 설명이 비어도 숙소명과 방 이름과 가격이 있으면 카드가 생긴다
        mockMvc.perform(post("/api/boards/" + code + "/candidates")
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"%s","roomIds":["%s"]}
                                """.formatted(AIRBNB_URL, roomId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].stayName").value("보테라 스마트하우스"))
                .andExpect(jsonPath("$[0].totalWon").isNumber())
                .andExpect(jsonPath("$[0].address").doesNotExist())
                .andExpect(jsonPath("$[0].locationDescription").doesNotExist());
    }

    // 같은 숙소가 두 플랫폼에 있고 값이 다른 것은 버그가 아니라 이 기능의 핵심이다.
    // 방 단위로 대응시킬 방법이 없어 플랫폼이 다르면 중복으로 보지 않는다
    @Test
    @DisplayName("시나리오 10 : 다른 플랫폼에서 올린 후보는 별개 카드로 남는다")
    void scenario10_KeepsCandidatesFromDifferentPlatforms() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);

        // when
        registerFirstRoomOf(owner, code, YEOGI_URL);
        registerFirstRoomOf(owner, code, YANOLJA_URL);

        // then
        mockMvc.perform(get("/api/boards/" + code + "/candidates").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates.length()").value(2))
                .andExpect(jsonPath("$.candidates[*].platform",
                        Matchers.containsInAnyOrder("YEOGI", "YANOLJA")));
    }

    @Test
    @DisplayName("시나리오 13 : 여행이 끝난 방에서는 후보를 올리거나 지울 수 없고 목록만 남는다")
    void scenario13_EndedBoardIsReadOnly() throws Exception {
        // given : 여행 중에 후보를 하나 올려 둔 방
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        registerFirstRoomOf(owner, code, YEOGI_URL);

        // when : 체크아웃(2026-09-11) 다음 날로 넘어간다
        clock.moveTo(LocalDate.of(2026, 9, 12));

        // then : 지난 날짜로 숙소를 다시 읽는 경로가 막힌다
        mockMvc.perform(post("/api/boards/" + code + "/candidates/preview")
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + YANOLJA_URL + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BOARD_ENDED"));

        // then : 이미 올라온 카드는 기록으로 남으므로 목록은 그대로 보인다
        MvcResult listed = mockMvc.perform(get("/api/boards/" + code + "/candidates").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates.length()").value(1))
                .andReturn();
        long candidateId = objectMapper.readTree(listed.getResponse().getContentAsString())
                .get("candidates").get(0).get("id").asLong();

        // then : 지우는 것도 막는다. 끝난 여행의 기록이 사라지면 정산 근거가 없어진다
        mockMvc.perform(delete("/api/boards/" + code + "/candidates/" + candidateId).cookie(owner))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BOARD_ENDED"));
    }

    private void registerFirstRoomOf(Cookie cookie, String code, String url) throws Exception {
        MvcResult preview = mockMvc.perform(post("/api/boards/" + code + "/candidates/preview")
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + url + "\"}"))
                .andReturn();
        String roomId = objectMapper.readTree(preview.getResponse().getContentAsString())
                .get("rooms").get(0).get("externalRoomId").asString();

        mockMvc.perform(post("/api/boards/" + code + "/candidates")
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"%s","roomIds":["%s"]}
                                """.formatted(url, roomId)))
                .andExpect(status().isCreated());
    }

    private List<String> previewRoomIds(Cookie cookie, String code) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/boards/" + code + "/candidates/preview")
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + YEOGI_URL + "\"}"))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("rooms").valueStream()
                .map(room -> room.get("externalRoomId").asString())
                .toList();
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
