package com.softeer.golroom.vote.presentation.response;

import com.softeer.golroom.candidate.presentation.response.CandidateResponse;
import com.softeer.golroom.vote.application.dto.CandidateTally;
import java.util.List;

public record CandidateTallyResponse(
        CandidateResponse candidate,
        int voteCount,
        int percentage,
        List<String> voters
) {
    public static CandidateTallyResponse from(CandidateTally tally) {
        return new CandidateTallyResponse(
                CandidateResponse.from(tally.card()),
                tally.voteCount(), tally.percentage(), tally.voterNicknames());
    }
}
