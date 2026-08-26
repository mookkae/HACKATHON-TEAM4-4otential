package com.softeer.golroom.board.application.dto;

import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.BoardMember;
import com.softeer.golroom.board.domain.PaymentMethod;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public record BoardInfo(
        String code,
        String name,
        LocalDate startDate,
        LocalDate endDate,
        int nights,
        int headcount,
        Long ownerId,
        Set<PaymentMethod> paymentMethods,
        List<BoardMemberInfo> members
) {
    public boolean hasMember(Long userId) {
        return members.stream().anyMatch(member -> member.userId().equals(userId));
    }

    public String nicknameOf(Long userId) {
        return members.stream()
                .filter(member -> member.userId().equals(userId))
                .map(BoardMemberInfo::nickname)
                .findFirst()
                .orElse(null);
    }

    public static BoardInfo of(Board board, List<BoardMember> members) {
        return new BoardInfo(
                board.getCode(),
                board.getName(),
                board.getPeriod().startDate(),
                board.getPeriod().endDate(),
                board.nights(),
                board.getHeadcount(),
                board.getOwner().getId(),
                board.getPaymentMethods(),
                members.stream().map(BoardMemberInfo::from).toList());
    }
}
