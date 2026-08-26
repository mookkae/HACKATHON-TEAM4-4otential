package com.softeer.golroom.vote.application.dto;

import com.softeer.golroom.vote.domain.VoteStatus;
import java.time.LocalDateTime;
import java.util.List;

public record VoteResult(
        Long voteId,
        Long boardId,
        VoteStatus status,
        LocalDateTime closedAt,
        String shareCode,
        int participantCount,
        int votedCount,
        List<CandidateTally> candidates,
        List<CandidateTally> winners,
        long version) {}
