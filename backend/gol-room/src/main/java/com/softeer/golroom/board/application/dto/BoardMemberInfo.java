package com.softeer.golroom.board.application.dto;

import com.softeer.golroom.board.domain.BoardMember;

public record BoardMemberInfo(Long userId, String nickname) {

    public static BoardMemberInfo from(BoardMember member) {
        return new BoardMemberInfo(member.getUser().getId(), member.getNickname());
    }
}
