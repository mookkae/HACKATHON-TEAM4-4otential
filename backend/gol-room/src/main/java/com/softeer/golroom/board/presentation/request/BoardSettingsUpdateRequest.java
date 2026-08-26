package com.softeer.golroom.board.presentation.request;

import com.softeer.golroom.board.application.dto.BoardSettingsCommand;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record BoardSettingsUpdateRequest(
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @Min(1) int headcount
) {
    public BoardSettingsCommand toCommand() {
        return new BoardSettingsCommand(startDate, endDate, headcount);
    }
}
