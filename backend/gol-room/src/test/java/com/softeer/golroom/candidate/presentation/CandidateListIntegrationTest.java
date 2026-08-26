package com.softeer.golroom.candidate.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.softeer.golroom.candidate.domain.AccommodationLink;
import com.softeer.golroom.candidate.domain.CancellationPolicy;
import com.softeer.golroom.candidate.domain.CheckInOut;
import com.softeer.golroom.candidate.domain.ParsedRoom;
import com.softeer.golroom.candidate.domain.ParsedStay;
import com.softeer.golroom.candidate.domain.Platform;
import com.softeer.golroom.candidate.domain.RoomCandidate;
import com.softeer.golroom.candidate.domain.RoomCandidateRepository;
import com.softeer.golroom.candidate.domain.RoomPrice;
import com.softeer.golroom.candidate.domain.StayQuery;
import com.softeer.golroom.support.IntegrationTestSupport;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * 쌓인 후보를 화면이 원하는 순서와 조건으로 끊어 주는 목록 조회
 * <p>
 * 링크를 읽는 부분은 LinkCandidateIntegrationTest 가 맡고, 여기서는 후보를 직접 심어
 * 정렬과 필터와 페이지 나누기만 본다
 * <p>
 * 1. 기본 조회
 * 정렬을 고르지 않으면 최신 등록순으로 오고 전체 개수가 함께 온다
 * <p>
 * 2. 페이지 넘기기
 * 끝까지 넘겨도 후보가 빠지거나 겹치지 않는다
 * <p>
 * 3. 가격 낮은 순
 * 총액이 낮은 후보가 먼저 오고, 가격을 읽지 못한 후보는 맨 뒤로 간다
 * <p>
 * 4. 무료취소 필터
 * 무료취소만 남기면 개수도 그 결과에 맞는다
 * <p>
 * 5. 체크인·체크아웃 시각 필터
 * 기준을 벗어나는 후보가 빠진다
 * <p>
 * 6. 필터와 정렬 함께
 * 걸러낸 결과 안에서만 정렬한다
 * <p>
 * 7. 빈 골룸방
 * 후보가 없으면 빈 목록과 개수 0 이 온다
 * <p>
 * 8. 잘못된 요청
 * 없는 정렬 값과 상한을 넘는 크기는 400 이고 어느 파라미터가 문제인지 알려준다
 * <p>
 * 9. 흐린 카드의 자리
 * 매진되거나 지워진 후보는 어떤 정렬에서도 뒤로 가고 전체 개수에는 들어간다
 */
@DisplayName("숙소 후보 목록 조회 통합 테스트")
class CandidateListIntegrationTest extends IntegrationTestSupport {

    private static final String COOKIE_NAME = "gr_uid";
    private static final String CREATE_BODY = """
            {"name":"강릉팟","startDate":"2026-09-06","endDate":"2026-09-11","headcount":4}
            """;
    private static final String LIST_PATH = "/api/boards/%s/candidates";
    // 방 생성 본문의 날짜·인원과 같아야 카드가 예전 기준으로 잡히지 않는다
    private static final StayQuery QUERY =
            StayQuery.of(LocalDate.of(2026, 9, 6), LocalDate.of(2026, 9, 11), 4);

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RoomCandidateRepository candidateRepository;

    @Test
    @DisplayName("시나리오 1 : 정렬을 고르지 않으면 최신 등록순으로 오고 전체 개수가 함께 온다")
    void scenario1_DefaultsToLatestWithTotalCount() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        seed(code, "1", 300_000L);
        seed(code, "2", 100_000L);
        seed(code, "3", 200_000L);

        // when & then : 나중에 올린 것이 위로 온다
        mockMvc.perform(get(LIST_PATH.formatted(code)).cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.candidates.length()").value(3))
                .andExpect(jsonPath("$.candidates[0].roomName").value("방3"))
                .andExpect(jsonPath("$.candidates[2].roomName").value("방1"))
                // then : 카드의 코멘트 수 자리
                .andExpect(jsonPath("$.candidates[0].commentCount").value(0));
    }

    // 타이브레이커가 없으면 여기서 한 장이 빠지고 다른 한 장이 두 번 나온다
    @Test
    @DisplayName("시나리오 2 : 페이지를 끝까지 넘겨도 후보가 빠지거나 겹치지 않는다")
    void scenario2_PagesThroughWithoutGapOrDuplicate() throws Exception {
        // given : 총액이 모두 같아 정렬 키만으로는 순서가 정해지지 않는다
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        for (int number = 1; number <= 5; number++) {
            seed(code, String.valueOf(number), 100_000L);
        }

        // when
        List<String> collected = new ArrayList<>();
        boolean hasNext = true;
        for (int page = 0; hasNext; page++) {
            JsonNode body = listBody(owner, code, "sort", "PRICE_LOW",
                    "page", String.valueOf(page), "size", "2");
            body.get("candidates").valueStream()
                    .map(candidate -> candidate.get("roomName").asString())
                    .forEach(collected::add);
            hasNext = body.get("hasNext").asBoolean();
        }

        // then
        assertThat(collected).doesNotHaveDuplicates()
                .containsExactly("방5", "방4", "방3", "방2", "방1");
    }

    @Test
    @DisplayName("시나리오 3 : 가격 낮은 순으로 정렬하면 가격을 읽지 못한 후보가 맨 뒤로 간다")
    void scenario3_SortsByPriceWithUnknownPriceLast() throws Exception {
        // given : 예약이 불가능한 방은 가격이 통째로 비어 있다
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        seed(code, "1", 300_000L);
        seedWithoutPrice(code, "2");
        seed(code, "3", 100_000L);

        // when & then
        mockMvc.perform(get(LIST_PATH.formatted(code)).cookie(owner).param("sort", "PRICE_LOW"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates[0].roomName").value("방3"))
                .andExpect(jsonPath("$.candidates[1].roomName").value("방1"))
                .andExpect(jsonPath("$.candidates[2].roomName").value("방2"));
    }

    @Test
    @DisplayName("시나리오 4 : 무료취소만 남기면 개수도 걸러낸 결과에 맞는다")
    void scenario4_FiltersByFreeCancellation() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        seed(code, "1", 100_000L, time(15, 0), time(11, 0), true);
        seed(code, "2", 200_000L, time(15, 0), time(11, 0), false);

        // when & then : 목록 머리말의 숫자가 목록 길이와 어긋나면 안 된다
        mockMvc.perform(get(LIST_PATH.formatted(code)).cookie(owner)
                        .param("freeCancellation", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.candidates.length()").value(1))
                .andExpect(jsonPath("$.candidates[0].roomName").value("방1"));
    }

    @Test
    @DisplayName("시나리오 5 : 체크인·체크아웃 시각으로 거르면 기준을 벗어나는 후보가 빠진다")
    void scenario5_FiltersByCheckInAndCheckOutTime() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        seed(code, "1", 100_000L, time(15, 0), time(11, 0), true);
        seed(code, "2", 200_000L, time(18, 0), time(11, 0), true);
        seed(code, "3", 300_000L, time(15, 0), time(10, 0), true);

        // when & then : 체크인 3시 이전
        mockMvc.perform(get(LIST_PATH.formatted(code)).cookie(owner)
                        .param("checkInBefore", "15:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.candidates[*].roomName",
                        org.hamcrest.Matchers.containsInAnyOrder("방1", "방3")));

        // when & then : 체크아웃 11시 이후
        mockMvc.perform(get(LIST_PATH.formatted(code)).cookie(owner)
                        .param("checkOutAfter", "11:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.candidates[*].roomName",
                        org.hamcrest.Matchers.containsInAnyOrder("방1", "방2")));
    }

    @Test
    @DisplayName("시나리오 6 : 필터와 정렬을 함께 걸면 걸러낸 결과 안에서만 정렬한다")
    void scenario6_SortsWithinFilteredResult() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        seed(code, "1", 100_000L, time(15, 0), time(11, 0), false);
        seed(code, "2", 300_000L, time(15, 0), time(11, 0), true);
        seed(code, "3", 200_000L, time(15, 0), time(11, 0), true);

        // when & then : 가장 싼 방1 은 무료취소가 아니라 빠진다
        mockMvc.perform(get(LIST_PATH.formatted(code)).cookie(owner)
                        .param("freeCancellation", "true")
                        .param("sort", "PRICE_LOW"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.candidates[0].roomName").value("방3"))
                .andExpect(jsonPath("$.candidates[1].roomName").value("방2"));
    }

    @Test
    @DisplayName("시나리오 7 : 후보가 없으면 빈 목록과 개수 0 이 온다")
    void scenario7_EmptyBoard() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);

        // when & then
        mockMvc.perform(get(LIST_PATH.formatted(code)).cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.candidates").isEmpty());
    }

    @Test
    @DisplayName("시나리오 8 : 다른 골룸방의 후보는 섞이지 않는다")
    void scenario8_ExcludesOtherBoards() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        String otherCode = createBoard(register("남남"));
        seed(code, "1", 100_000L);
        seed(otherCode, "2", 200_000L);

        // when & then
        mockMvc.perform(get(LIST_PATH.formatted(code)).cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.candidates[0].roomName").value("방1"));
    }

    @Test
    @DisplayName("시나리오 9 : 없는 정렬 값은 400 이고 어느 파라미터가 문제인지 알려준다")
    void scenario9_RejectUnknownSort() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);

        // when & then
        mockMvc.perform(get(LIST_PATH.formatted(code)).cookie(owner).param("sort", "CHEAPEST"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.errors[0].field").value("sort"));
    }

    @Test
    @DisplayName("시나리오 10 : 상한을 넘는 크기와 음수 페이지는 400 이다")
    void scenario10_RejectOutOfRangePaging() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);

        // when & then
        mockMvc.perform(get(LIST_PATH.formatted(code)).cookie(owner).param("size", "999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.errors[0].field").value("size"));

        mockMvc.perform(get(LIST_PATH.formatted(code)).cookie(owner).param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("page"));
    }

    // 지워진 후보와 매진된 후보는 화면에 흐리게 남는다(#39). 고를 수 없는 카드가 첫 장을 차지하면
    // "가격 낮은 순" 첫 줄이 못 고르는 카드가 된다
    @Test
    @DisplayName("시나리오 9 : 매진과 지워진 후보는 가격 순에서도 뒤로 가고 개수에는 들어간다")
    void scenario9_DimmedCandidatesGoLast() throws Exception {
        // given : 가장 싼 것을 지우고, 그다음 싼 것은 매진이다
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        seed(code, "1", 300_000L);
        seedSoldOut(code, "2", 100_000L);
        Long cheapest = seed(code, "3", 50_000L);

        mockMvc.perform(delete(LIST_PATH.formatted(code) + "/" + cheapest).cookie(owner))
                .andExpect(status().isNoContent());

        // when & then : 고를 수 있는 것 → 매진 → 지워진 것 순이고, 그 안에서만 가격 순이다
        mockMvc.perform(get(LIST_PATH.formatted(code)).param("sort", "PRICE_LOW").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.candidates[0].totalWon").value(300_000))
                .andExpect(jsonPath("$.candidates[0].availability").value("AVAILABLE"))
                .andExpect(jsonPath("$.candidates[1].totalWon").value(100_000))
                .andExpect(jsonPath("$.candidates[1].availability").value("SOLD_OUT"))
                .andExpect(jsonPath("$.candidates[2].totalWon").value(50_000))
                .andExpect(jsonPath("$.candidates[2].availability").value("DELETED"));
    }

    // 방장이 날짜를 바꾸면 그 방 후보 카드의 가격은 전부 예전 기준이 된다
    @Test
    @DisplayName("시나리오 10 : 방 일정이 바뀌면 후보 카드가 예전 기준으로 내려온다")
    void scenario10_MarksStaleAfterSettingsChange() throws Exception {
        // given
        Cookie owner = register("김골룸");
        String code = createBoard(owner);
        seed(code, "1", 100_000L);

        mockMvc.perform(get(LIST_PATH.formatted(code)).cookie(owner))
                .andExpect(jsonPath("$.candidates[0].stale").value(false));

        // when : 하루 미룬다
        mockMvc.perform(put("/api/boards/" + code + "/settings")
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"startDate":"2026-09-07","endDate":"2026-09-11","headcount":4}
                                """))
                .andExpect(status().isOk());

        // then : 값은 그대로 두고 예전 기준이라는 것만 알린다
        mockMvc.perform(get(LIST_PATH.formatted(code)).cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates[0].stale").value(true))
                .andExpect(jsonPath("$.candidates[0].totalWon").value(100_000));
    }

    private JsonNode listBody(Cookie cookie, String code, String... params) throws Exception {
        var request = get(LIST_PATH.formatted(code)).cookie(cookie);
        for (int index = 0; index < params.length; index += 2) {
            request = request.param(params[index], params[index + 1]);
        }
        MvcResult result = mockMvc.perform(request).andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private LocalTime time(int hour, int minute) {
        return LocalTime.of(hour, minute);
    }

    private Long seed(String code, String roomId, Long totalWon) {
        return seed(code, roomId, totalWon, time(15, 0), time(11, 0), true);
    }

    // 플랫폼에서 방이 다 팔린 후보. 지워진 후보와 함께 목록 뒤로 밀린다
    private Long seedSoldOut(String code, String roomId, Long totalWon) {
        return save(code, roomId, new RoomPrice(totalWon, null),
                time(15, 0), time(11, 0), true, true);
    }

    private void seedWithoutPrice(String code, String roomId) {
        save(code, roomId, null, time(15, 0), time(11, 0), true, false);
    }

    private Long seed(String code, String roomId, Long totalWon,
                      LocalTime checkIn, LocalTime checkOut, boolean freeCancellation) {
        return save(code, roomId, new RoomPrice(totalWon, null),
                checkIn, checkOut, freeCancellation, false);
    }

    // @CreatedDate 는 값을 지정할 수 없고 한 테스트 안의 여러 저장이 같은 순간에 몰릴 수 있어,
    // 등록 시각을 저장한 순서대로 벌려 둔다. 최신 등록순 검증이 여기에 걸려 있다
    private Long save(String code, String roomId, RoomPrice price,
                      LocalTime checkIn, LocalTime checkOut, boolean freeCancellation,
                      boolean soldOut) {
        ParsedRoom room = new ParsedRoom(roomId, "방" + roomId, price,
                new CheckInOut(text(checkIn), checkIn, text(checkOut), checkOut),
                new CancellationPolicy(freeCancellation, null), null,
                soldOut, "https://img.example.com/room.jpg");
        ParsedStay stay = new ParsedStay("스카이베이호텔 경포", "강원 강릉시 강문동 258-4",
                "해변 도보 5분", 37.8038, 128.9082, "https://img.example.com/stay.jpg",
                List.of("주차", "사우나"), List.of(room));

        RoomCandidate saved = candidateRepository.save(RoomCandidate.fromLink(code,
                new AccommodationLink(Platform.YEOGI, "49688"), stay, room,
                "https://www.yeogi.com/domestic-accommodations/49688", 1L, QUERY));

        jdbcTemplate.update("update room_candidates set created_at = ? where id = ?",
                LocalDateTime.of(2026, 9, 1, 0, 0).plusMinutes(saved.getId()), saved.getId());
        return saved.getId();
    }

    private String text(LocalTime time) {
        return time == null ? null : time.toString();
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
