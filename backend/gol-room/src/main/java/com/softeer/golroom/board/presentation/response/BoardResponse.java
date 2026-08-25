package com.softeer.golroom.board.presentation.response;

import com.softeer.golroom.board.application.dto.BoardInfo;
import com.softeer.golroom.board.domain.PaymentMethod;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public record BoardResponse(
        String code,
        String name,
        LocalDate startDate,
        LocalDate endDate,
        int nights,
        int headcount,
        Long ownerId,
        Set<PaymentMethod> paymentMethods,
        List<MemberResponse> members
) {
    public static BoardResponse from(BoardInfo info) {
        return new BoardResponse(
                info.code(), info.name(), info.startDate(), info.endDate(),
                info.nights(), info.headcount(), info.ownerId(), info.paymentMethods(),
                info.members().stream().map(MemberResponse::from).toList());
    }
}
