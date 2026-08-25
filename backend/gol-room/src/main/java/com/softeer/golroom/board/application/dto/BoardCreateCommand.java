package com.softeer.golroom.board.application.dto;

import java.time.LocalDate;

public record BoardCreateCommand(
        String name,
        LocalDate startDate,
        LocalDate endDate,
        int headcount
) {
}
