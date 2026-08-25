package com.softeer.golroom.candidate.application.dto;

import java.util.List;

public record LinkRegisterCommand(
        String url,
        List<String> roomIds
) {
}
