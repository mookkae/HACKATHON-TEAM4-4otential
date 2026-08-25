package com.softeer.golroom.board.presentation.request;

import jakarta.validation.constraints.Size;

// 닉네임을 비우면 진입 화면에서 정한 값을 그대로 쓴다
public record BoardJoinRequest(
        @Size(max = 10, message = "닉네임은 10자 이내로 입력해 주세요.")
        String nickname
) {
}
