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

    public User getByToken(String token) {
        return userRepository.findByToken(token)
                .orElseThrow(() -> new BusinessException(UserErrorCode.UNIDENTIFIED));
    }
}
