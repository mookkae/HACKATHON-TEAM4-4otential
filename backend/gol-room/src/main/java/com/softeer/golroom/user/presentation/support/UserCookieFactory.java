package com.softeer.golroom.user.presentation.support;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class UserCookieFactory {

    public static final String COOKIE_NAME = "gr_uid";

    private static final Duration TTL = Duration.ofDays(7);

    // SameSite=Strict 로 두면 외부 메신저의 초대 링크를 타고 들어올 때 쿠키가 실리지 않아
    // 매번 새 사용자로 잡힌다
    public ResponseCookie create(String token) {
        return ResponseCookie.from(COOKIE_NAME, token)
                .httpOnly(true)
                .secure(true)
                .sameSite("Lax")
                .path("/")
                .maxAge(TTL)
                .build();
    }
}
