package com.softeer.golroom.vote.application.dto;

import java.util.List;

public record CandidateTally(
        Long candidateId,
        String title,
        Integer price,
        String originalUrl,
        int voteCount,
        int percentage,
        List<String> voterNicknames) {}
