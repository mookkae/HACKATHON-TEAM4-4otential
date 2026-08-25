package com.softeer.golroom.user.presentation.support;

import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.user.application.UserService;
import com.softeer.golroom.user.application.dto.UserIdentity;
import com.softeer.golroom.user.exception.UserErrorCode;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.Arrays;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {

    private static final String RECOVERY_PARAMETER = "me";

    private final UserService userService;
    private final UserCookieFactory cookieFactory;

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentUser.class)
                && UserIdentity.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(@NonNull MethodParameter parameter,
                                  ModelAndViewContainer container,
                                  NativeWebRequest webRequest,
                                  WebDataBinderFactory binderFactory) {

        HttpServletRequest request = webRequest.getNativeRequest(HttpServletRequest.class);
        if (request == null) {
            throw new BusinessException(UserErrorCode.UNIDENTIFIED);
        }

        Optional<String> fromCookie = readCookie(request);
        if (fromCookie.isPresent()) {
            return userService.identify(fromCookie.get());
        }

        // 시크릿창이나 다른 브라우저로 열어도 주소에 실린 토큰만 있으면 같은 사람으로 이어진다
        String recovery = request.getParameter(RECOVERY_PARAMETER);
        if (recovery == null || recovery.isBlank()) {
            throw new BusinessException(UserErrorCode.UNIDENTIFIED);
        }
        UserIdentity identity = userService.identify(recovery);
        reissueCookie(webRequest, identity);
        return identity;
    }

    private Optional<String> readCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        return Arrays.stream(cookies)
                .filter(cookie -> UserCookieFactory.COOKIE_NAME.equals(cookie.getName()))
                .map(Cookie::getValue)
                .filter(value -> !value.isBlank())
                .findFirst();
    }

    private void reissueCookie(NativeWebRequest webRequest, UserIdentity identity) {
        HttpServletResponse response = webRequest.getNativeResponse(HttpServletResponse.class);
        if (response != null) {
            response.addHeader(
                    HttpHeaders.SET_COOKIE, cookieFactory.create(identity.token()).toString());
        }
    }
}
