package com.softeer.golroom.board.domain;

import com.softeer.golroom.board.exception.BoardErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TravelPeriodTest {

    @DisplayName("여행 기간에서 숙박 일수를 센다")
    @ParameterizedTest(name = "{0} 부터 {1} 까지면 {2}박")
    @CsvSource({
            // 하루만 묵는 가장 흔한 경우
            "2026-09-10, 2026-09-11, 1",
            // 주말 2박
            "2026-09-10, 2026-09-12, 2",
            // 달을 넘어가도 날짜 차이로 센다
            "2026-09-29, 2026-10-02, 3"
    })
    void countsNights(LocalDate startDate, LocalDate endDate, int expected) {
        // given & when
        TravelPeriod period = TravelPeriod.of(startDate, endDate);

        // then
        assertThat(period.nights()).isEqualTo(expected);
    }

    // 체크아웃이 체크인보다 이르면 야놀자 조회가 빈 결과로 돌아와 원인을 찾기 어려워진다
    @DisplayName("체크아웃이 체크인보다 늦지 않으면 만들 수 없다")
    @ParameterizedTest(name = "{0} 부터 {1} 까지")
    @CsvSource({
            // 같은 날은 숙박이 아니다
            "2026-09-10, 2026-09-10",
            // 뒤집힌 입력
            "2026-09-12, 2026-09-10"
    })
    void rejectsInvalidPeriod(LocalDate startDate, LocalDate endDate) {
        // when & then
        assertThatThrownBy(() -> TravelPeriod.of(startDate, endDate))
                .isInstanceOf(BusinessException.class)
                .hasMessage(BoardErrorCode.INVALID_PERIOD.message());
    }

    // 경계가 규칙의 전부다. 오늘 출발하는 방은 만들 수 있어야 하고, 어제 출발은 막아야 한다
    @DisplayName("체크인이 오늘보다 앞선지 답한다")
    @ParameterizedTest(name = "체크인 {0}, 오늘 {1} 이면 {2}")
    @CsvSource({
            // 오늘 체크인 — 숙소 사이트도 당일 예약을 막지 않는다
            "2026-09-10, 2026-09-10, false",
            "2026-09-11, 2026-09-10, false",
            // 이슈 #44 가 막으려는 경우
            "2026-09-09, 2026-09-10, true"
    })
    void tellsWhetherItStartsBeforeToday(LocalDate startDate, LocalDate today, boolean expected) {
        // given
        TravelPeriod period = TravelPeriod.of(startDate, startDate.plusDays(2));

        // when & then
        assertThat(period.startsBefore(today)).isEqualTo(expected);
    }

    // 체크아웃 당일은 아직 여행 중이다. 그날 오전에 방이 잠기면 정산이 끊긴다
    @DisplayName("오늘 기준으로 여행이 끝났는지 답한다")
    @ParameterizedTest(name = "체크아웃 {0}, 오늘 {1} 이면 {2}")
    @CsvSource({
            "2026-09-12, 2026-09-01, false",
            "2026-09-12, 2026-09-11, false",
            // 체크아웃 당일 — 아직 끝나지 않았다
            "2026-09-12, 2026-09-12, false",
            "2026-09-12, 2026-09-13, true"
    })
    void tellsWhetherTravelHasEnded(LocalDate endDate, LocalDate today, boolean expected) {
        // given
        TravelPeriod period = TravelPeriod.of(endDate.minusDays(2), endDate);

        // when & then
        assertThat(period.hasEndedOn(today)).isEqualTo(expected);
    }
}
