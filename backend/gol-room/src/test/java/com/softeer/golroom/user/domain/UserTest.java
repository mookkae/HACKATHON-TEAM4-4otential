package com.softeer.golroom.user.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UserTest {

    // 토큰이 비어 있으면 그 사람은 다음 요청에서 자신을 증명할 수단이 없다
    // 값이 겹치지 않는 것은 UUID 가, 겹친 값을 거부하는 것은 uk_users_token 이 맡는다
    @DisplayName("사용자를 만들면 토큰이 붙는다")
    @Test
    void assignsToken() {
        // given & when
        User user = User.of("최화진");

        // then
        assertThat(user.getToken()).isNotBlank();
        assertThat(UUID.fromString(user.getToken())).isNotNull();
    }
}
