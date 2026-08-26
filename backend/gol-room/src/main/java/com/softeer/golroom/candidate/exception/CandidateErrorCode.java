package com.softeer.golroom.candidate.exception;

import com.softeer.golroom.common.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum CandidateErrorCode implements ErrorCode {

    UNSUPPORTED_LINK(HttpStatus.BAD_REQUEST,
            "야놀자, 여기어때, 에어비앤비 숙소 링크만 불러올 수 있습니다."),
    LINK_READ_FAILED(HttpStatus.BAD_GATEWAY,
            "숙소 정보를 불러오지 못했습니다. 잠시 뒤 다시 시도해 주세요."),
    ROOM_NOT_FOUND(HttpStatus.BAD_REQUEST, "선택한 방을 찾을 수 없습니다. 목록을 다시 불러와 주세요."),
    DUPLICATE_CANDIDATE(HttpStatus.CONFLICT, "이미 등록된 숙소입니다."),
    CANDIDATE_NOT_FOUND(HttpStatus.NOT_FOUND, "후보를 찾을 수 없습니다."),
    NOT_REMOVABLE(HttpStatus.FORBIDDEN, "올린 사람과 방장만 후보를 지울 수 있습니다."),
    NOT_RESTORABLE(HttpStatus.FORBIDDEN, "올린 사람과 방장만 지워진 후보를 되살릴 수 있습니다."),
    CANDIDATE_LOCKED_BY_VOTE(HttpStatus.CONFLICT, "투표가 진행 중이라 후보를 지울 수 없습니다."),
    REFRESH_COOLDOWN(HttpStatus.CONFLICT, "방금 다시 확인했어요. 잠시 뒤 다시 시도해 주세요.");

    private final HttpStatus status;
    private final String message;

    CandidateErrorCode(HttpStatus status, String message) {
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
