package com.softeer.golroom.candidate.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CheckInOutTest {

    // 야놀자·여기어때는 "15:00" 처럼 시각 하나를 주지만
    // 에어비앤비는 "오후 3:00~오후 8:00" 처럼 범위를 산문으로 준다.
    // 표시 문구를 따로 두어야 에어비앤비의 종료 시각이 사라지지 않는다
    @DisplayName("표시 문구와 비교용 시각을 함께 갖는다")
    @Test
    void keepsBothTextAndTime() {
        // given & when
        CheckInOut times = new CheckInOut(
                "오후 3:00~오후 8:00", LocalTime.of(15, 0), "오전 11:00 전까지", LocalTime.of(11, 0));

        // then
        assertThat(times.checkInText()).isEqualTo("오후 3:00~오후 8:00");
        assertThat(times.checkInFrom()).isEqualTo(LocalTime.of(15, 0));
    }

    // 후보를 쌓아둔 뒤에는 재조회 기능이 없다. 지금 비교용 시각을 안 남기면
    // 나중에 체크인 시간 필터가 생겨도 이미 쌓인 카드는 영영 거를 수 없다
    @DisplayName("시각을 읽어내지 못한 플랫폼은 문구만 남기고 비교에서 빠진다")
    @Test
    void allowsMissingTime() {
        // given & when
        CheckInOut times = new CheckInOut("체크인 시간 미정", null, null, null);

        // then
        assertThat(times.checkInFrom()).isNull();
        assertThat(times.checkOutText()).isNull();
    }

    // 비교용 시각은 표시 문구를 읽어서 만든다. 그래서 시각만 있고 문구가 없는 조합은
    // 나올 수 없다. 그런 값이 만들어지면 카드의 그 줄이 통째로 빈칸이 되고 원인도 안 보인다
    @DisplayName("문구 없이 시각만 있는 값은 만들 수 없다")
    @Test
    void rejectsTimeWithoutText() {
        // when & then
        assertThatThrownBy(() -> new CheckInOut(null, LocalTime.of(15, 0), "11:00", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CheckInOut("15:00", null, null, LocalTime.of(11, 0)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
