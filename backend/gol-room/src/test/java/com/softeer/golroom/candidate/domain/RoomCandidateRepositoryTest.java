package com.softeer.golroom.candidate.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.softeer.golroom.candidate.application.CandidateSort;
import com.softeer.golroom.support.IntegrationTestSupport;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

/**
 * 목록 조회 쿼리만 따로 검증한다.
 * <p>
 * 조건을 넘기지 않았을 때 그 조건이 무시되는지, 그리고 가격이 없는 후보가 가격 정렬에서
 * 뒤로 가는지가 이 쿼리에서 가장 깨지기 쉬운 두 곳이다. MySQL 은 nulls last 구문이 없어
 * 하이버네이트가 대신 만들어 주는데, 그것이 실제로 도는지 여기서 확인한다.
 */
@DisplayName("숙소 후보 목록 조회 쿼리")
class RoomCandidateRepositoryTest extends IntegrationTestSupport {

    private static final String BOARD_CODE = "ABCD23456789";
    private static final String OTHER_BOARD_CODE = "ZZZZ98765432";
    private static final Long REGISTRANT_ID = 1L;

    @Autowired
    private RoomCandidateRepository candidateRepository;

    @DisplayName("조건을 넘기지 않으면 그 골룸방의 후보가 모두 나온다")
    @Test
    void returnsAllWhenNoFilterGiven() {
        // given
        save("1", 100_000L, time(15, 0), time(11, 0), true);
        save("2", 200_000L, time(18, 0), time(10, 0), false);

        // when
        Page<RoomCandidate> found = candidateRepository.findPage(
                BOARD_CODE, null, null, null, page(CandidateSort.LATEST));

        // then
        assertThat(found.getTotalElements()).isEqualTo(2);
    }

    @DisplayName("다른 골룸방의 후보는 섞이지 않는다")
    @Test
    void excludesOtherBoards() {
        // given
        save("1", 100_000L, time(15, 0), time(11, 0), true);
        candidateRepository.save(candidate(OTHER_BOARD_CODE, "9",
                new RoomPrice(100_000L, null), time(15, 0), time(11, 0), true));

        // when
        Page<RoomCandidate> found = candidateRepository.findPage(
                BOARD_CODE, null, null, null, page(CandidateSort.LATEST));

        // then
        assertThat(found.getTotalElements()).isEqualTo(1);
    }

    @DisplayName("무료취소만 남기면 무료취소가 아닌 후보는 빠진다")
    @Test
    void filtersByFreeCancellation() {
        // given
        save("1", 100_000L, time(15, 0), time(11, 0), true);
        save("2", 200_000L, time(15, 0), time(11, 0), false);

        // when
        Page<RoomCandidate> found = candidateRepository.findPage(
                BOARD_CODE, true, null, null, page(CandidateSort.LATEST));

        // then
        assertThat(found.getContent())
                .extracting(RoomCandidate::getExternalRoomId)
                .containsExactly("1");
    }

    @DisplayName("체크인 시각으로 거르면 기준보다 늦게 체크인하는 후보는 빠진다")
    @Test
    void filtersByCheckInTime() {
        // given
        save("1", 100_000L, time(15, 0), time(11, 0), true);
        save("2", 200_000L, time(18, 0), time(11, 0), true);

        // when
        Page<RoomCandidate> found = candidateRepository.findPage(
                BOARD_CODE, null, time(15, 0), null, page(CandidateSort.LATEST));

        // then
        assertThat(found.getContent())
                .extracting(RoomCandidate::getExternalRoomId)
                .containsExactly("1");
    }

    @DisplayName("체크아웃 시각으로 거르면 기준보다 일찍 체크아웃하는 후보는 빠진다")
    @Test
    void filtersByCheckOutTime() {
        // given
        save("1", 100_000L, time(15, 0), time(11, 0), true);
        save("2", 200_000L, time(15, 0), time(10, 0), true);

        // when
        Page<RoomCandidate> found = candidateRepository.findPage(
                BOARD_CODE, null, null, time(11, 0), page(CandidateSort.LATEST));

        // then
        assertThat(found.getContent())
                .extracting(RoomCandidate::getExternalRoomId)
                .containsExactly("1");
    }

    // 파서가 시각을 읽지 못한 후보를 "3시 이전 체크인" 결과에 넣으면 사실이 아닌 것을 보여주게 된다
    @DisplayName("체크인 시각을 읽지 못한 후보는 시간 조건을 걸면 빠진다")
    @Test
    void excludesUnknownCheckInTimeWhenFiltering() {
        // given
        save("1", 100_000L, time(15, 0), time(11, 0), true);
        save("2", 200_000L, null, null, true);

        // when
        Page<RoomCandidate> found = candidateRepository.findPage(
                BOARD_CODE, null, time(15, 0), null, page(CandidateSort.LATEST));

        // then
        assertThat(found.getContent())
                .extracting(RoomCandidate::getExternalRoomId)
                .containsExactly("1");
    }

    @DisplayName("가격 낮은 순으로 정렬하면 총액이 낮은 후보가 먼저 온다")
    @Test
    void sortsByLowestPrice() {
        // given
        save("1", 300_000L, time(15, 0), time(11, 0), true);
        save("2", 100_000L, time(15, 0), time(11, 0), true);
        save("3", 200_000L, time(15, 0), time(11, 0), true);

        // when
        Page<RoomCandidate> found = candidateRepository.findPage(
                BOARD_CODE, null, null, null, page(CandidateSort.PRICE_LOW));

        // then
        assertThat(found.getContent())
                .extracting(RoomCandidate::getExternalRoomId)
                .containsExactly("2", "3", "1");
    }

    // 예약이 불가능한 방은 가격이 통째로 비어 있다. 그것이 "가장 싼 숙소" 로 맨 위에 오면 안 된다
    @DisplayName("가격이 없는 후보는 가격 정렬에서 맨 뒤로 간다")
    @Test
    void sortsCandidatesWithoutPriceLast() {
        // given
        candidateRepository.save(
                candidate(BOARD_CODE, "1", null, time(15, 0), time(11, 0), true));
        save("2", 200_000L, time(15, 0), time(11, 0), true);
        save("3", 100_000L, time(15, 0), time(11, 0), true);

        // when
        Page<RoomCandidate> found = candidateRepository.findPage(
                BOARD_CODE, null, null, null, page(CandidateSort.PRICE_LOW));

        // then
        assertThat(found.getContent())
                .extracting(RoomCandidate::getExternalRoomId)
                .containsExactly("3", "2", "1");
    }

    // 타이브레이커가 없으면 여기서 페이지를 넘길 때 한 장이 빠지고 다른 한 장이 두 번 나온다
    @DisplayName("총액이 같은 후보가 있어도 페이지를 넘길 때 순서가 흔들리지 않는다")
    @Test
    void keepsStableOrderWhenPricesTie() {
        // given
        save("1", 100_000L, time(15, 0), time(11, 0), true);
        save("2", 100_000L, time(15, 0), time(11, 0), true);
        save("3", 100_000L, time(15, 0), time(11, 0), true);
        save("4", 100_000L, time(15, 0), time(11, 0), true);

        // when
        List<String> collected = new java.util.ArrayList<>();
        for (int number = 0; number < 2; number++) {
            collected.addAll(candidateRepository.findPage(BOARD_CODE, null, null, null,
                            PageRequest.of(number, 2, CandidateSort.PRICE_LOW.sort()))
                    .getContent().stream().map(RoomCandidate::getExternalRoomId).toList());
        }

        // then
        assertThat(collected).doesNotHaveDuplicates().containsExactly("4", "3", "2", "1");
    }

    private PageRequest page(CandidateSort sort) {
        return PageRequest.of(0, 20, sort.sort());
    }

    private LocalTime time(int hour, int minute) {
        return LocalTime.of(hour, minute);
    }

    private void save(String roomId, Long totalWon,
                      LocalTime checkIn, LocalTime checkOut, boolean freeCancellation) {
        candidateRepository.save(candidate(BOARD_CODE, roomId,
                new RoomPrice(totalWon, null), checkIn, checkOut, freeCancellation));
    }

    private RoomCandidate candidate(String boardCode, String roomId, RoomPrice price,
                                    LocalTime checkIn, LocalTime checkOut,
                                    boolean freeCancellation) {
        ParsedRoom room = new ParsedRoom(roomId, "스탠다드 더블", price,
                new CheckInOut(text(checkIn), checkIn, text(checkOut), checkOut),
                new CancellationPolicy(freeCancellation, null), null,
                false, "https://img.example.com/room.jpg");
        ParsedStay stay = new ParsedStay("스카이베이호텔 경포", "강원 강릉시 강문동 258-4",
                "해변 도보 5분", 37.8038, 128.9082, "https://img.example.com/stay.jpg",
                List.of(), List.of(room));

        return RoomCandidate.fromLink(boardCode,
                new AccommodationLink(Platform.YEOGI, "49688"), stay, room,
                "https://www.yeogi.com/domestic-accommodations/49688", REGISTRANT_ID,
                StayQuery.of(LocalDate.of(2026, 9, 6), LocalDate.of(2026, 9, 8), 4));
    }

    private String text(LocalTime time) {
        return time == null ? null : time.toString();
    }
}
