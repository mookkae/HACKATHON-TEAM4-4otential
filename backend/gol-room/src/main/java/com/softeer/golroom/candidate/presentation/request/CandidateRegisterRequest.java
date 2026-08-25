package com.softeer.golroom.candidate.presentation.request;

import com.softeer.golroom.candidate.application.dto.LinkRegisterCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record CandidateRegisterRequest(
        @NotBlank String url,
        @NotEmpty List<String> roomIds
) {

    public LinkRegisterCommand toCommand() {
        return new LinkRegisterCommand(url, roomIds);
    }
}
