package com.softeer.golroom.vote.presentation.response;

import com.softeer.golroom.vote.application.dto.ShareResult;
import java.time.LocalDateTime;
import java.util.List;

public record ShareResultResponse(
        Long voteId,
        Long boardId,
        LocalDateTime closedAt,
        List<CandidateTallyResponse> winners
) {
    public static ShareResultResponse from(ShareResult result) {
        return new ShareResultResponse(
                result.voteId(), result.boardId(), result.closedAt(),
                result.winners().stream().map(CandidateTallyResponse::from).toList());
    }
}
