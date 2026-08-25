package com.softeer.golroom.candidate.domain;

import jakarta.persistence.Embeddable;

// 총액은 박 수를 곱한 뒤의 값이다. 골룸방마다 박 수가 다르므로 1박 단가는 저장하지 않는다
@Embeddable
public record RoomPrice(
        Long totalWon,
        Long originalWon
) {

    public RoomPrice {
        if (totalWon == null || totalWon < 0) {
            throw new IllegalArgumentException("총액이 올바르지 않습니다: " + totalWon);
        }
        if (originalWon != null && originalWon < totalWon) {
            throw new IllegalArgumentException(
                    "정가가 총액보다 낮습니다: " + originalWon + " < " + totalWon);
        }
    }

    public Integer discountRate() {
        if (originalWon == null || originalWon == 0L) {
            return null;
        }
        return (int) ((originalWon - totalWon) * 100 / originalWon);
    }
}
