package com.softeer.golroom.user.application;

import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.user.domain.User;
import com.softeer.golroom.user.application.dto.UserIdentity;
import com.softeer.golroom.user.domain.UserRepository;
import com.softeer.golroom.user.exception.UserErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;

    @Transactional
    public UserIdentity register(String nickname) {
        return UserIdentity.from(userRepository.save(User.of(nickname)));
    }

    public UserIdentity identify(String token) {
        return UserIdentity.from(getByToken(token));
    }

    // 토큰은 표현 계층에서 한 번만 푼다. 그 아래로는 userId 만 흐르고, 엔티티는 여기로 얻는다
    public User getById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new BusinessException(UserErrorCode.UNIDENTIFIED));
    }

    public User getByToken(String token) {
        return userRepository.findByToken(token)
                .orElseThrow(() -> new BusinessException(UserErrorCode.UNIDENTIFIED));
    }
}
