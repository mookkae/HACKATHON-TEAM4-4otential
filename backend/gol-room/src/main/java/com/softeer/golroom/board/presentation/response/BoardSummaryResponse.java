package com.softeer.golroom.board.presentation.response;

import com.softeer.golroom.board.application.dto.BoardSummaryInfo;
import java.time.LocalDate;

public record BoardSummaryResponse(
        String code,
        String name,
        LocalDate startDate,
        LocalDate endDate,
        int headcount
) {
    public static BoardSummaryResponse from(BoardSummaryInfo info) {
        return new BoardSummaryResponse(
                info.code(), info.name(), info.startDate(), info.endDate(), info.headcount());
    }
}
