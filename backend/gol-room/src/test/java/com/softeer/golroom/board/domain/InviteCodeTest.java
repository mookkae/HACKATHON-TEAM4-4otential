package com.softeer.golroom.board.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class InviteCodeTest {

    // 참여는 링크와 QR 로만 한다. 손으로 칠 일이 없으니 짧게 둘 이유가 없고,
    // 짧으면 무차별 대입으로 남의 골룸방에 들어갈 수 있다
    @DisplayName("발급한 코드는 12자이고 URL 에 그대로 실을 수 있는 글자만 쓴다")
    @Test
    void issuesUrlSafeCode() {
        // given & when
        Set<InviteCode> codes = new HashSet<>();
        IntStream.range(0, 500).forEach(index -> codes.add(InviteCode.issue()));

        // then
        assertThat(codes).allSatisfy(code -> assertThat(code.value()).matches("[A-HJ-NP-Z2-9]{12}"));
    }

    @DisplayName("연속해서 뽑은 코드가 서로 다르다")
    @Test
    void issuesDistinctCodes() {
        // given & when
        Set<InviteCode> codes = new HashSet<>();
        IntStream.range(0, 500).forEach(index -> codes.add(InviteCode.issue()));

        // then : 32의 12제곱 공간에서 500개가 겹치면 난수원을 의심해야 한다
        assertThat(codes).hasSize(500);
    }

    // 링크의 코드 부분은 사용자가 임의로 고쳐 보낼 수 있다. 형식 검사가 타입 안에 있어야 한다
    @DisplayName("규칙에 맞지 않는 값으로는 만들 수 없다")
    @ParameterizedTest(name = "{0} 은 초대 코드가 아니다")
    @ValueSource(strings = {
            // 길이가 모자란다
            "ABCDEFGHJKL",
            // 길이가 넘친다
            "ABCDEFGHJKLM2",
            // 알파벳에서 뺀 글자가 들어 있다
            "ABCDEFGHJKL0",
            // 소문자는 쓰지 않는다
            "abcdefghjklm"
    })
    void rejectsMalformedValue(String value) {
        // when & then
        assertThatThrownBy(() -> new InviteCode(value))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
