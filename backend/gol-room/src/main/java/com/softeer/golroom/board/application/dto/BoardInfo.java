package com.softeer.golroom.board.application.dto;

import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.BoardMembers;
import com.softeer.golroom.board.domain.PaymentMethod;
import com.softeer.golroom.candidate.domain.StayQuery;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public record BoardInfo(
        // 알림과 투표는 방을 id 로 가리킨다. 응답에는 내보내지 않고 도메인 사이에서만 쓴다
        Long id,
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
    // 후보 카드의 가격이 어느 기준으로 매겨져야 하는지. 숙소 조회 URL 도 이 값으로 만들어진다
    public StayQuery stayQuery() {
        return StayQuery.of(startDate, endDate, headcount);
    }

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

    public static BoardInfo of(Board board, BoardMembers members) {
        return new BoardInfo(
                board.getId(),
                board.getCode(),
                board.getName(),
                board.getPeriod().startDate(),
                board.getPeriod().endDate(),
                board.nights(),
                board.getHeadcount(),
                board.getOwner().getId(),
                board.getPaymentMethods(),
                members.values().stream().map(BoardMemberInfo::from).toList());
    }
}
