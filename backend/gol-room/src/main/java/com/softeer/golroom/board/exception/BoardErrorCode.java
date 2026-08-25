package com.softeer.golroom.board.exception;

import com.softeer.golroom.common.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum BoardErrorCode implements ErrorCode {

    BOARD_NOT_FOUND(HttpStatus.NOT_FOUND, "골룸방을 찾을 수 없습니다. 초대 링크를 다시 확인해 주세요."),
    INVALID_PERIOD(HttpStatus.BAD_REQUEST, "체크아웃 날짜는 체크인 날짜보다 뒤여야 합니다."),
    DUPLICATE_NICKNAME(HttpStatus.CONFLICT, "이미 같은 닉네임의 참여자가 있습니다. 다른 닉네임으로 들어와 주세요."),
    HEADCOUNT_EXCEEDED(HttpStatus.CONFLICT, "골룸방 인원이 모두 찼습니다."),
    NOT_A_MEMBER(HttpStatus.FORBIDDEN, "이 골룸방의 참여자만 할 수 있습니다.");

    private final HttpStatus status;
    private final String message;

    BoardErrorCode(HttpStatus status, String message) {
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
