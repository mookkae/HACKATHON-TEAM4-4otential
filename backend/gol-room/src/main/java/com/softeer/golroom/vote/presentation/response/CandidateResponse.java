package com.softeer.golroom.vote.presentation.response;

import com.softeer.golroom.vote.application.dto.CandidateTally;
import java.util.List;

public record CandidateResponse(
        Long candidateId,
        String title,
        Integer price,
        String originalUrl,
        int voteCount,
        int percentage,
        List<String> voters
) {
    public static CandidateResponse from(CandidateTally tally) {
        return new CandidateResponse(
                tally.candidateId(), tally.title(), tally.price(), tally.originalUrl(),
                tally.voteCount(), tally.percentage(), tally.voterNicknames());
    }
}
