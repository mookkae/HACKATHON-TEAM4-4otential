package com.softeer.golroom.vote.exception;

import com.softeer.golroom.common.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum VoteErrorCode implements ErrorCode {

    NOT_HOST(HttpStatus.FORBIDDEN, "골룸장만 할 수 있습니다."),
    VOTE_NOT_FOUND(HttpStatus.NOT_FOUND, "투표를 찾을 수 없습니다."),
    VOTE_ALREADY_OPEN(HttpStatus.CONFLICT, "이미 진행 중인 투표가 있습니다."),
    NO_CANDIDATES(HttpStatus.BAD_REQUEST, "활성 후보가 없어 투표를 열 수 없습니다."),
    VOTE_CLOSED(HttpStatus.CONFLICT, "이미 마감된 투표입니다."),
    CANDIDATE_NOT_FOUND(HttpStatus.NOT_FOUND, "투표 대상 후보를 찾을 수 없습니다."),
    DUPLICATE_CAST(HttpStatus.CONFLICT, "같은 후보에는 중복으로 투표할 수 없습니다.");

    private final HttpStatus status;
    private final String message;

    VoteErrorCode(HttpStatus status, String message) {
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
