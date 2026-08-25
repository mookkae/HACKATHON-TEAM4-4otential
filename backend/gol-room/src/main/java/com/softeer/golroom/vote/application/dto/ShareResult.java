package com.softeer.golroom.vote.application.dto;

import java.time.LocalDateTime;
import java.util.List;

public record ShareResult(
        Long voteId,
        Long boardId,
        LocalDateTime closedAt,
        List<CandidateTally> winners) {}
