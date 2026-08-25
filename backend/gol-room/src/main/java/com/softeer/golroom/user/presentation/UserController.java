package com.softeer.golroom.user.presentation;

import com.softeer.golroom.user.application.UserService;
import com.softeer.golroom.user.application.dto.UserIdentity;
import com.softeer.golroom.user.presentation.request.UserRegisterRequest;
import com.softeer.golroom.user.presentation.response.UserResponse;
import com.softeer.golroom.user.presentation.support.CurrentUser;
import com.softeer.golroom.user.presentation.support.UserCookieFactory;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;
    private final UserCookieFactory cookieFactory;

    @PostMapping
    public ResponseEntity<UserResponse> register(@Valid @RequestBody UserRegisterRequest request) {
        UserIdentity identity = userService.register(request.nickname());

        return ResponseEntity.created(URI.create("/api/users/me"))
                .header(HttpHeaders.SET_COOKIE, cookieFactory.create(identity.token()).toString())
                .body(UserResponse.from(identity));
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(@CurrentUser UserIdentity identity) {
        return ResponseEntity.ok(UserResponse.from(identity));
    }
}
