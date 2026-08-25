package com.softeer.golroom.board.presentation.request;

import com.softeer.golroom.board.application.dto.BoardCreateCommand;
import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record BoardCreateRequest(
        @NotBlank(message = "골룸방 이름을 입력해 주세요.")
        @Size(max = 20, message = "골룸방 이름은 20자 이내로 입력해 주세요.")
        String name,

        @NotNull(message = "체크인 날짜를 입력해 주세요.")
        LocalDate startDate,

        @NotNull(message = "체크아웃 날짜를 입력해 주세요.")
        LocalDate endDate,

        @Min(value = 1, message = "인원은 1명 이상이어야 합니다.")
        @Max(value = 8, message = "인원은 최대 8명입니다.")
        int headcount
) {
    public BoardCreateCommand toCommand() {
        return new BoardCreateCommand(name, startDate, endDate, headcount);
    }
}
