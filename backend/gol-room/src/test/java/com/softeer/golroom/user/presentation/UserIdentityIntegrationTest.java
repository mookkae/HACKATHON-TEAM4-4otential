package com.softeer.golroom.user.presentation;

import com.softeer.golroom.support.IntegrationTestSupport;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 익명 토큰으로 사람을 구분하는 흐름을 컨트롤러에서 저장소까지
 * <p>
 * 1. 발급과 재사용
 * 닉네임만 넣으면 토큰이 쿠키로 내려오고, 그 쿠키만으로 내 정보가 조회된다
 * <p>
 * 2. 쿠키 속성
 * 브라우저 스크립트가 읽을 수 없어야 하고, 외부 메신저 링크를 타고 들어와도 실려야 한다
 * <p>
 * 3. 복귀 파라미터
 * 쿠키가 없어도 me 파라미터만 있으면 같은 사람으로 이어지고 쿠키가 다시 발급된다
 * <p>
 * 4. 미식별
 * 쿠키도 me 도 없으면 401 이다
 */
@DisplayName("참여자 식별 통합 테스트")
class UserIdentityIntegrationTest extends IntegrationTestSupport {

    private static final String COOKIE_NAME = "gr_uid";

    @Test
    @DisplayName("시나리오 1 : 닉네임 등록 -> 쿠키 수령 -> 그 쿠키로 내 정보 조회")
    void scenario1_RegisterThenReadMe() throws Exception {
        // given : 닉네임만 보내 등록한다
        Cookie cookie = register();

        // when & then : 받은 쿠키만으로 인증된다
        mockMvc.perform(get("/api/users/me").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("김골룸"))
                .andExpect(jsonPath("$.token").value(cookie.getValue()));
    }

    @Test
    @DisplayName("시나리오 2 : 쿠키는 스크립트가 읽을 수 없고 외부 링크 유입에도 실린다")
    void scenario2_CookieAttributes() throws Exception {
        // given : 등록으로 Set-Cookie 헤더를 받는다
        MvcResult result = mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"김골룸\"}"))
                .andExpect(status().isCreated())
                .andReturn();

        // when
        String setCookie = result.getResponse().getHeader("Set-Cookie");

        // then : SameSite 가 Strict 면 메신저 링크를 타고 올 때 쿠키가 빠져 매번 새 사람이 된다
        assertThat(setCookie).contains("HttpOnly");
        assertThat(setCookie).contains("SameSite=Lax");
        assertThat(setCookie).contains("Path=/");
        assertThat(setCookie).contains("Max-Age=604800");
    }

    @Test
    @DisplayName("시나리오 3 : 쿠키가 없어도 me 파라미터로 같은 사람으로 이어지고 쿠키가 다시 발급된다")
    void scenario3_RecoverByQueryParameter() throws Exception {
        // given : 등록으로 토큰을 받아두고 쿠키는 버린다
        String token = register().getValue();

        // when : 시크릿창처럼 쿠키 없이 me 만 들고 들어온다
        MvcResult result = mockMvc.perform(get("/api/users/me").param("me", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("김골룸"))
                .andReturn();

        // then : 다음 요청부터는 쿠키로 이어지도록 다시 심어준다
        assertThat(result.getResponse().getHeader("Set-Cookie")).contains(COOKIE_NAME + "=" + token);
    }

    @Test
    @DisplayName("시나리오 4 : 쿠키도 me 도 없으면 401 이다")
    void scenario4_Unidentified() throws Exception {
        // when & then
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNIDENTIFIED"));
    }

    private Cookie register() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"" + "김골룸" + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return result.getResponse().getCookie(COOKIE_NAME);
    }
}
