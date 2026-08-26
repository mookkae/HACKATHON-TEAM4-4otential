package com.softeer.golroom.vote.presentation.response;

import com.softeer.golroom.vote.application.dto.VoteResult;
import com.softeer.golroom.vote.domain.VoteStatus;
import java.time.LocalDateTime;
import java.util.List;

public record VoteResponse(
        Long voteId,
        Long boardId,
        VoteStatus status,
        LocalDateTime closedAt,
        String shareCode,
        int participantCount,
        int votedCount,
        List<CandidateTallyResponse> candidates,
        List<CandidateTallyResponse> winners,
        long version
) {
    public static VoteResponse from(VoteResult result) {
        return new VoteResponse(
                result.voteId(), result.boardId(), result.status(), result.closedAt(), result.shareCode(),
                result.participantCount(), result.votedCount(),
                result.candidates().stream().map(CandidateTallyResponse::from).toList(),
                result.winners().stream().map(CandidateTallyResponse::from).toList(),
                result.version());
    }
}
