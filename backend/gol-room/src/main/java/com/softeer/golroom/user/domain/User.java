package com.softeer.golroom.user.domain;

import com.softeer.golroom.common.domain.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

// 회원가입과 로그인이 없다. 서버가 발급한 토큰 하나로 사람을 구분한다
@Getter
@Entity
@Table(name = "users",
        uniqueConstraints = @UniqueConstraint(name = "uk_users_token", columnNames = "token"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 36)
    private String token;
    
    @Column(nullable = false, length = 10)
    private String nickname;

    private User(String token, String nickname) {
        this.token = token;
        this.nickname = nickname;
    }

    public static User of(String nickname) {
        return new User(UUID.randomUUID().toString(), nickname);
    }
}
