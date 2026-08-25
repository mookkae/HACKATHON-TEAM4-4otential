package com.softeer.golroom.user.exception;

import com.softeer.golroom.common.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum UserErrorCode implements ErrorCode {

    UNIDENTIFIED(HttpStatus.UNAUTHORIZED, "참여자 정보를 확인할 수 없습니다. 초대 링크로 다시 들어와 주세요.");

    private final HttpStatus status;
    private final String message;

    UserErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    @Override
    public String code() {
        return name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }

    @Override
    public String message() {
        return message;
    }
}
