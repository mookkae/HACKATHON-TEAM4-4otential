package com.softeer.golroom.infrastructure.candidate;

public record CandidateInfo(
        Long candidateId, Long boardId, String title,
        Integer price, String originalUrl, boolean active) {}
