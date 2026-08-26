package com.softeer.golroom.board.application.dto;

import com.softeer.golroom.board.domain.Board;
import java.time.LocalDate;

// 재방문 진입 화면의 목록에는 참여자까지 필요 없다
public record BoardSummaryInfo(
        String code,
        String name,
        LocalDate startDate,
        LocalDate endDate,
        int headcount
) {
    public static BoardSummaryInfo from(Board board) {
        return new BoardSummaryInfo(
                board.getCode(), board.getName(),
                board.getPeriod().startDate(), board.getPeriod().endDate(),
                board.getHeadcount());
    }
}
