package com.softeer.golroom.vote.presentation.request;

import jakarta.validation.constraints.NotNull;

public record VoteCastRequest(
        @NotNull(message = "후보를 선택해 주세요.")
        Long candidateId
) {
}
