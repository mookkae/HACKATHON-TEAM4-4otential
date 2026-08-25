package com.softeer.golroom.user.application.dto;

import com.softeer.golroom.user.domain.User;

// JPA 엔티티를 응용 계층 밖으로 내보내지 않기 위한 읽기 전용 표현이다
public record UserIdentity(Long id, String token, String nickname) {

    public static UserIdentity from(User user) {
        return new UserIdentity(user.getId(), user.getToken(), user.getNickname());
    }
}
