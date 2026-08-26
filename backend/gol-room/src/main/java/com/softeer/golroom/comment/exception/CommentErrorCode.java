package com.softeer.golroom.comment.exception;

import com.softeer.golroom.common.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum CommentErrorCode implements ErrorCode {

    COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "코멘트를 찾을 수 없습니다."),
    COMMENT_FORBIDDEN(HttpStatus.FORBIDDEN, "본인이 작성한 코멘트만 수정하거나 삭제할 수 있습니다."),
    CANDIDATE_NOT_FOUND(HttpStatus.NOT_FOUND, "이 골룸방에 없는 숙소 후보입니다."),
    CANDIDATE_DELETED(HttpStatus.CONFLICT, "지워진 후보에는 코멘트를 남길 수 없습니다.");

    private final HttpStatus status;
    private final String message;

    CommentErrorCode(HttpStatus status, String message) {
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
