package com.softeer.golroom.board.presentation.response;

import com.softeer.golroom.board.application.dto.BoardMemberInfo;

public record MemberResponse(
        Long userId,
        String nickname
) {

    public static MemberResponse from(BoardMemberInfo info) {
        return new MemberResponse(info.userId(), info.nickname());
    }
}
