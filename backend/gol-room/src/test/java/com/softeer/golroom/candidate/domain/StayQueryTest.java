package com.softeer.golroom.candidate.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class StayQueryTest {

    @DisplayName("체크인과 체크아웃 사이의 박 수를 센다")
    @Test
    void countsNights() {
        // given & when
        StayQuery query = StayQuery.of(LocalDate.of(2026, 9, 6), LocalDate.of(2026, 9, 11), 2);

        // then
        assertThat(query.nights()).isEqualTo(5);
    }

    @DisplayName("체크아웃이 체크인보다 뒤가 아니면 만들 수 없다")
    @Test
    void rejectsNonPositivePeriod() {
        // when & then
        assertThatThrownBy(() ->
                StayQuery.of(LocalDate.of(2026, 9, 6), LocalDate.of(2026, 9, 6), 2))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @DisplayName("인원이 1 명보다 적으면 만들 수 없다")
    @Test
    void rejectsNonPositiveGuests() {
        // when & then
        assertThatThrownBy(() ->
                StayQuery.of(LocalDate.of(2026, 9, 6), LocalDate.of(2026, 9, 11), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
