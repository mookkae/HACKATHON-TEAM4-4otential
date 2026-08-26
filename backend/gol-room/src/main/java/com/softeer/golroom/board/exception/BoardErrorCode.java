package com.softeer.golroom.board.exception;

import com.softeer.golroom.common.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum BoardErrorCode implements ErrorCode {

    BOARD_NOT_FOUND(HttpStatus.NOT_FOUND, "골룸방을 찾을 수 없습니다. 초대 링크를 다시 확인해 주세요."),
    INVALID_PERIOD(HttpStatus.BAD_REQUEST, "체크아웃 날짜는 체크인 날짜보다 뒤여야 합니다."),
    PAST_START_DATE(HttpStatus.BAD_REQUEST, "지난 날짜로는 골룸방을 만들 수 없습니다. 체크인 날짜를 다시 골라 주세요."),
    DUPLICATE_NICKNAME(HttpStatus.CONFLICT, "이미 같은 닉네임의 참여자가 있습니다. 다른 닉네임으로 들어와 주세요."),
    HEADCOUNT_EXCEEDED(HttpStatus.CONFLICT, "골룸방 인원이 모두 찼습니다."),
    BOARD_ENDED(HttpStatus.CONFLICT, "여행이 끝난 골룸방입니다. 후보를 새로 올리거나 지울 수 없습니다."),
    NOT_A_MEMBER(HttpStatus.FORBIDDEN, "이 골룸방의 참여자만 할 수 있습니다."),
    NOT_HOST(HttpStatus.FORBIDDEN, "골룸장만 할 수 있습니다."),
    HEADCOUNT_BELOW_MEMBERS(HttpStatus.CONFLICT, "이미 들어온 참여자보다 적은 인원으로는 바꿀 수 없습니다."),
    SETTINGS_LOCKED_BY_VOTE(HttpStatus.CONFLICT, "투표가 진행 중이라 방 설정을 바꿀 수 없습니다.");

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
