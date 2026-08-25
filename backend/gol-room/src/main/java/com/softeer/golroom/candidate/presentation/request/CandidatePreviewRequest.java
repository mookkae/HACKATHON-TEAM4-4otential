package com.softeer.golroom.candidate.presentation.request;

import jakarta.validation.constraints.NotBlank;

public record CandidatePreviewRequest(@NotBlank String url) {}
