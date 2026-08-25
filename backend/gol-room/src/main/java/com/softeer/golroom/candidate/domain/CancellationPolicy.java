package com.softeer.golroom.candidate.domain;

import jakarta.persistence.Embeddable;

@Embeddable
public record CancellationPolicy(boolean free, String text) {

    public String displayText() {
        if (text != null && !text.isBlank()) {
            return text;
        }
        return free ? "무료취소" : "무료취소 불가";
    }
}
