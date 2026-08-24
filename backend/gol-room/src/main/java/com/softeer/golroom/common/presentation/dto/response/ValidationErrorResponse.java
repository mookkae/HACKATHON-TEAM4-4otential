package com.softeer.golroom.common.presentation.dto.response;

public record ValidationErrorResponse(
        String field,
        String message
) {
}
