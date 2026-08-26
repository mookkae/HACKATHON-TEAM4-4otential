package com.softeer.golroom.board.application.dto;

import java.time.LocalDate;

public record BoardSettingsCommand(
        LocalDate startDate,
        LocalDate endDate,
        int headcount
) {
}
