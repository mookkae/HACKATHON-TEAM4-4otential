package com.softeer.golroom.user.presentation.response;

import com.softeer.golroom.user.application.dto.UserIdentity;

public record UserResponse(
        Long id,
        String token,
        String nickname
) {
    public static UserResponse from(UserIdentity identity) {
        return new UserResponse(identity.id(), identity.token(), identity.nickname());
    }
}
